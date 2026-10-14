/* ==========================================================================
   HIRRAPP ENTERPRISE DEVELOPER PORTAL LOGIC MODULE
   Module 30: Integration API Documentation & Developer Portal
   ========================================================================== */

(function () {
    'use strict';

    // State
    let fullCatalog = [];
    let currentFilterDomain = 'ALL';
    let pendingExplorerRequest = null;

    // DOM Elements
    const elements = {
        valTotalEndpoints: document.getElementById('valTotalEndpoints'),
        valTotalDomains: document.getElementById('valTotalDomains'),
        valEndpointRatio: document.getElementById('valEndpointRatio'),
        valWebhookEvents: document.getElementById('valWebhookEvents'),
        btnDownloadSpec: document.getElementById('btnDownloadSpec'),
        navTabs: document.querySelectorAll('.nav-tab'),
        tabPanels: document.querySelectorAll('.tab-panel'),
        catalogSearch: document.getElementById('catalogSearch'),
        domainFilterPills: document.getElementById('domainFilterPills'),
        endpointCatalogContainer: document.getElementById('endpointCatalogContainer'),
        // Explorer
        explorerForm: document.getElementById('explorerForm'),
        expMethod: document.getElementById('expMethod'),
        expPath: document.getElementById('expPath'),
        expAuthHeader: document.getElementById('expAuthHeader'),
        expBody: document.getElementById('expBody'),
        expBodyGroup: document.getElementById('expBodyGroup'),
        mutatingWarningBox: document.getElementById('mutatingWarningBox'),
        btnExecuteRequest: document.getElementById('btnExecuteRequest'),
        btnResetExplorer: document.getElementById('btnResetExplorer'),
        badgeHttpStatus: document.getElementById('badgeHttpStatus'),
        badgeDuration: document.getElementById('badgeDuration'),
        explorerResponseContainer: document.getElementById('explorerResponseContainer'),
        // Modal
        modalConfirmMutation: document.getElementById('modalConfirmMutation'),
        confirmMethodBadge: document.getElementById('confirmMethodBadge'),
        confirmPathText: document.getElementById('confirmPathText'),
        btnCancelMutation: document.getElementById('btnCancelMutation'),
        btnProceedMutation: document.getElementById('btnProceedMutation'),
        btnCloseConfirmModal: document.getElementById('btnCloseConfirmModal'),
        // Webhooks
        signatureVerifierForm: document.getElementById('signatureVerifierForm'),
        sigSecret: document.getElementById('sigSecret'),
        sigPayload: document.getElementById('sigPayload'),
        sigHeader: document.getElementById('sigHeader'),
        sigResultBox: document.getElementById('sigResultBox'),
        tableWebhookEventsBody: document.querySelector('#tableWebhookEvents tbody'),
        webhookCodeSamplesContainer: document.getElementById('webhookCodeSamplesContainer'),
        // Examples
        codeExamplesContainer: document.getElementById('codeExamplesContainer')
    };

    // Initialize Portal
    document.addEventListener('DOMContentLoaded', init);

    function init() {
        bindTabEvents();
        bindExplorerEvents();
        bindWebhookEvents();
        loadPortalStats();
        loadCatalog();
        loadWebhookDocs();
        loadCodeExamples();
    }

    // 1. Navigation & Tabs
    function bindTabEvents() {
        elements.navTabs.forEach(tab => {
            tab.addEventListener('click', () => {
                const targetId = tab.getAttribute('data-tab');
                elements.navTabs.forEach(t => t.classList.remove('active'));
                elements.tabPanels.forEach(p => p.classList.remove('active'));

                tab.classList.add('active');
                const targetPanel = document.getElementById(targetId);
                if (targetPanel) targetPanel.classList.add('active');
            });
        });

        if (elements.btnDownloadSpec) {
            elements.btnDownloadSpec.addEventListener('click', () => {
                window.open('/api/v1/integrations/docs/openapi', '_blank');
            });
        }
    }

    // 2. Load Stats
    async function loadPortalStats() {
        try {
            const res = await fetch('/api/v1/integrations/docs/stats');
            if (!res.ok) return;
            const body = await res.json();
            if (body.success && body.data) {
                const s = body.data;
                if (elements.valTotalEndpoints) elements.valTotalEndpoints.textContent = s.totalEndpoints;
                if (elements.valTotalDomains) elements.valTotalDomains.textContent = s.totalDomains;
                if (elements.valEndpointRatio) elements.valEndpointRatio.textContent = `${s.readEndpointsCount} Read / ${s.mutatingEndpointsCount} Mutating`;
                if (elements.valWebhookEvents) elements.valWebhookEvents.textContent = s.totalWebhookEvents;
            }
        } catch (e) {
            console.warn('Failed to load portal stats:', e);
        }
    }

    // 3. Load & Render API Catalog
    async function loadCatalog() {
        try {
            const res = await fetch('/api/v1/integrations/docs/catalog');
            if (!res.ok) throw new Error('HTTP ' + res.status);
            const body = await res.json();
            if (body.success && Array.isArray(body.data)) {
                fullCatalog = body.data;
                renderDomainPills(fullCatalog);
                renderEndpoints(fullCatalog, currentFilterDomain, '');
            }
        } catch (e) {
            if (elements.endpointCatalogContainer) {
                elements.endpointCatalogContainer.innerHTML = `<div class="alert-box alert-warning">Failed to load API catalog: ${escapeHtml(e.message)}</div>`;
            }
        }
    }

    function renderDomainPills(domains) {
        if (!elements.domainFilterPills) return;
        elements.domainFilterPills.innerHTML = '<button class="pill active" data-domain="ALL">All Domains</button>';

        domains.forEach(d => {
            const btn = document.createElement('button');
            btn.className = 'pill';
            btn.setAttribute('data-domain', d.id);
            btn.textContent = `${d.name} (${d.endpointCount})`;
            btn.addEventListener('click', () => {
                elements.domainFilterPills.querySelectorAll('.pill').forEach(p => p.classList.remove('active'));
                btn.classList.add('active');
                currentFilterDomain = d.id;
                renderEndpoints(fullCatalog, currentFilterDomain, elements.catalogSearch.value);
            });
            elements.domainFilterPills.appendChild(btn);
        });

        // Pill 'All Domains' handler
        elements.domainFilterPills.querySelector('[data-domain="ALL"]').addEventListener('click', (e) => {
            elements.domainFilterPills.querySelectorAll('.pill').forEach(p => p.classList.remove('active'));
            e.target.classList.add('active');
            currentFilterDomain = 'ALL';
            renderEndpoints(fullCatalog, currentFilterDomain, elements.catalogSearch.value);
        });

        // Search Input filter
        if (elements.catalogSearch) {
            elements.catalogSearch.addEventListener('input', (e) => {
                renderEndpoints(fullCatalog, currentFilterDomain, e.target.value);
            });
        }
    }

    function renderEndpoints(domains, filterDomain, query) {
        if (!elements.endpointCatalogContainer) return;
        const q = (query || '').toLowerCase().trim();

        let filteredDomains = domains;
        if (filterDomain !== 'ALL') {
            filteredDomains = domains.filter(d => d.id === filterDomain);
        }

        let html = '';
        let totalRendered = 0;

        filteredDomains.forEach(domain => {
            const matchingEndpoints = domain.endpoints.filter(ep => {
                if (!q) return true;
                return ep.path.toLowerCase().includes(q) ||
                    ep.summary.toLowerCase().includes(q) ||
                    ep.method.toLowerCase().includes(q) ||
                    domain.name.toLowerCase().includes(q);
            });

            if (matchingEndpoints.length === 0) return;
            totalRendered += matchingEndpoints.length;

            html += `<div class="domain-section mt-16">
                <h3 style="margin-bottom:8px; display:flex; align-items:center; gap:8px;">
                    ${escapeHtml(domain.name)}
                    <span class="badge badge-muted">${matchingEndpoints.length}</span>
                </h3>
                <p class="text-xs text-muted" style="margin-bottom:12px;">${escapeHtml(domain.description)}</p>
                <div class="endpoints-group">`;

            matchingEndpoints.forEach(ep => {
                const methodClass = 'method-' + ep.method.toLowerCase();
                const isMutating = ep.mutating;

                html += `
                <div class="endpoint-card" id="card_${ep.id}">
                    <div class="endpoint-header" onclick="window.toggleEndpointCard('${ep.id}')">
                        <div class="endpoint-summary-left">
                            <span class="method-badge ${methodClass}">${ep.method}</span>
                            <span class="endpoint-path">${escapeHtml(ep.path)}</span>
                            <span class="endpoint-summary-text">&mdash; ${escapeHtml(ep.summary)}</span>
                        </div>
                        <div class="endpoint-summary-right">
                            <span class="badge ${ep.authRequirement.includes('None') ? 'badge-muted' : 'badge-info'}">${escapeHtml(ep.authRequirement)}</span>
                            <button type="button" class="btn btn-secondary btn-try" onclick="event.stopPropagation(); window.openInExplorer('${ep.id}')">
                                Try in Explorer
                            </button>
                        </div>
                    </div>
                    <div class="endpoint-body">
                        <div class="endpoint-meta-grid">
                            <div class="meta-field">
                                <label>Required Roles</label>
                                <span>${ep.requiredRoles && ep.requiredRoles.length ? ep.requiredRoles.join(', ') : 'Public / None'}</span>
                            </div>
                            <div class="meta-field">
                                <label>Rate Limit</label>
                                <span>${escapeHtml(ep.rateLimit || '120 req/min')}</span>
                            </div>
                            <div class="meta-field">
                                <label>State Mutating</label>
                                <span>${isMutating ? '<span class="text-danger">Yes (Requires Live Confirmation)</span>' : '<span class="text-muted">No (Read-Only)</span>'}</span>
                            </div>
                        </div>

                        <p class="text-sm text-secondary">${escapeHtml(ep.description)}</p>

                        ${renderParametersTable(ep.parameters)}

                        ${ep.sampleRequest ? `
                            <div class="mt-12">
                                <label style="font-size:11px; font-weight:600; text-transform:uppercase; color:var(--text-muted);">Sample Request Body</label>
                                <div class="code-block"><pre>${escapeHtml(ep.sampleRequest)}</pre></div>
                            </div>
                        ` : ''}

                        ${ep.sampleResponse ? `
                            <div class="mt-12">
                                <label style="font-size:11px; font-weight:600; text-transform:uppercase; color:var(--text-muted);">Sample Response (200/201)</label>
                                <div class="code-block"><pre>${escapeHtml(ep.sampleResponse)}</pre></div>
                            </div>
                        ` : ''}
                    </div>
                </div>`;
            });

            html += `</div></div>`;
        });

        if (totalRendered === 0) {
            html = `<div class="empty-state" style="padding:40px; text-align:center;">
                <p>No endpoints match the filter criteria "${escapeHtml(q)}".</p>
            </div>`;
        }

        elements.endpointCatalogContainer.innerHTML = html;
    }

    function renderParametersTable(params) {
        if (!params || !params.length) return '';
        let rows = params.map(p => `
            <tr>
                <td><code>${escapeHtml(p.name)}</code></td>
                <td><span class="badge badge-muted">${escapeHtml(p.in)}</span></td>
                <td>${escapeHtml(p.type)}</td>
                <td>${p.required ? '<span class="text-danger">Yes</span>' : 'No'}</td>
                <td>${escapeHtml(p.description)}</td>
            </tr>
        `).join('');

        return `
        <div class="mt-12">
            <label style="font-size:11px; font-weight:600; text-transform:uppercase; color:var(--text-muted);">Parameters</label>
            <div class="table-responsive mt-4">
                <table class="data-table">
                    <thead>
                        <tr><th>Name</th><th>In</th><th>Type</th><th>Required</th><th>Description</th></tr>
                    </thead>
                    <tbody>${rows}</tbody>
                </table>
            </div>
        </div>`;
    }

    // Global helper to toggle cards
    window.toggleEndpointCard = function (id) {
        const card = document.getElementById('card_' + id);
        if (card) {
            card.classList.toggle('expanded');
        }
    };

    // Pre-populate Explorer
    window.openInExplorer = function (endpointId) {
        let found = null;
        for (const d of fullCatalog) {
            for (const ep of d.endpoints) {
                if (ep.id === endpointId) {
                    found = ep;
                    break;
                }
            }
            if (found) break;
        }

        if (!found) return;

        // Switch to explorer tab
        const explorerTab = document.querySelector('[data-tab="tabExplorer"]');
        if (explorerTab) explorerTab.click();

        // Populate fields
        elements.expMethod.value = found.method;
        elements.expPath.value = found.path;
        handleMethodChange();

        if (found.sampleRequest && (found.method === 'POST' || found.method === 'PUT' || found.method === 'PATCH')) {
            elements.expBody.value = found.sampleRequest;
        } else {
            elements.expBody.value = '';
        }

        window.scrollTo({ top: 0, behavior: 'smooth' });
    };

    // 4. API Explorer Form
    function bindExplorerEvents() {
        if (!elements.explorerForm) return;

        elements.expMethod.addEventListener('change', handleMethodChange);

        elements.explorerForm.addEventListener('submit', (e) => {
            e.preventDefault();
            const method = elements.expMethod.value.toUpperCase();
            const isMutating = ['POST', 'PUT', 'DELETE', 'PATCH'].includes(method);

            const reqPayload = {
                method: method,
                path: elements.expPath.value.trim(),
                headers: {},
                body: elements.expBody.value ? elements.expBody.value.trim() : null,
                confirmedMutation: false
            };

            const customAuth = elements.expAuthHeader.value.trim();
            if (customAuth) {
                if (customAuth.toLowerCase().startsWith('x-api-key:')) {
                    reqPayload.headers['X-API-KEY'] = customAuth.substring(10).trim();
                } else {
                    reqPayload.headers['Authorization'] = customAuth;
                }
            }

            if (isMutating) {
                pendingExplorerRequest = reqPayload;
                openConfirmModal(method, reqPayload.path);
            } else {
                executeExplorerRequest(reqPayload);
            }
        });

        if (elements.btnResetExplorer) {
            elements.btnResetExplorer.addEventListener('click', () => {
                elements.expMethod.value = 'GET';
                elements.expPath.value = '/api/v1/integrations/catalog';
                elements.expAuthHeader.value = '';
                elements.expBody.value = '';
                handleMethodChange();
                clearResponsePanel();
            });
        }

        // Modal triggers
        if (elements.btnCloseConfirmModal) elements.btnCloseConfirmModal.addEventListener('click', closeConfirmModal);
        if (elements.btnCancelMutation) elements.btnCancelMutation.addEventListener('click', closeConfirmModal);
        if (elements.btnProceedMutation) {
            elements.btnProceedMutation.addEventListener('click', () => {
                closeConfirmModal();
                if (pendingExplorerRequest) {
                    pendingExplorerRequest.confirmedMutation = true;
                    executeExplorerRequest(pendingExplorerRequest);
                }
            });
        }
    }

    function handleMethodChange() {
        const method = elements.expMethod.value.toUpperCase();
        const isMutating = ['POST', 'PUT', 'DELETE', 'PATCH'].includes(method);

        if (elements.expBodyGroup) {
            elements.expBodyGroup.style.display = (method === 'POST' || method === 'PUT' || method === 'PATCH') ? 'block' : 'none';
        }
        if (elements.mutatingWarningBox) {
            elements.mutatingWarningBox.style.display = isMutating ? 'flex' : 'none';
        }
    }

    function openConfirmModal(method, path) {
        if (!elements.modalConfirmMutation) return;
        elements.confirmMethodBadge.textContent = method;
        elements.confirmMethodBadge.className = 'badge method-' + method.toLowerCase();
        elements.confirmPathText.textContent = path;
        elements.modalConfirmMutation.classList.add('show');
    }

    function closeConfirmModal() {
        if (elements.modalConfirmMutation) {
            elements.modalConfirmMutation.classList.remove('show');
        }
    }

    async function executeExplorerRequest(reqPayload) {
        setLoadingState(true);
        try {
            const res = await fetch('/api/v1/integrations/docs/explorer/execute', {
                method: 'POST',
                headers: {
                    'Content-Type': 'application/json',
                    'Accept': 'application/json'
                },
                body: JSON.stringify(reqPayload)
            });

            const data = await res.json();
            setLoadingState(false);

            if (data.success && data.data) {
                renderExplorerResponse(data.data);
            } else {
                renderExplorerError(data.message || 'Request execution failed');
            }
        } catch (e) {
            setLoadingState(false);
            renderExplorerError(e.message);
        }
    }

    function setLoadingState(loading) {
        if (elements.btnExecuteRequest) {
            elements.btnExecuteRequest.disabled = loading;
            elements.btnExecuteRequest.innerHTML = loading ? 'Executing...' : '<svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><polygon points="5 3 19 12 5 21 5 3"/></svg> Send Request';
        }
    }

    function renderExplorerResponse(resp) {
        const is2xx = resp.status >= 200 && resp.status < 300;
        const is4xx = resp.status >= 400 && resp.status < 500;
        const statusClass = is2xx ? 'badge-success' : is4xx ? 'badge-warning' : 'badge-danger';

        elements.badgeHttpStatus.textContent = resp.statusText || ('HTTP ' + resp.status);
        elements.badgeHttpStatus.className = 'badge ' + statusClass;
        elements.badgeDuration.textContent = resp.durationMs + ' ms';

        let bodyFormatted = '';
        if (typeof resp.responseBody === 'object') {
            bodyFormatted = JSON.stringify(resp.responseBody, null, 2);
        } else {
            bodyFormatted = String(resp.responseBody || '');
        }

        let headersHtml = '';
        if (resp.headers) {
            headersHtml = Object.entries(resp.headers)
                .map(([k, v]) => `<div><strong>${escapeHtml(k)}:</strong> ${escapeHtml(v)}</div>`)
                .join('');
        }

        elements.explorerResponseContainer.innerHTML = `
            ${resp.redactedCount > 0 ? `
                <div class="alert-box alert-warning mb-12">
                    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 22s8-4 8-10V5l-8-3-8 3v7c0 6 8 10 8 10z"/></svg>
                    <span><strong>Secret Protection:</strong> ${resp.redactedCount} sensitive fields (secrets/tokens) were automatically masked in this response.</span>
                </div>
            ` : ''}
            <div class="mb-12">
                <label style="font-size:11px; font-weight:600; text-transform:uppercase; color:var(--text-muted);">Response Headers</label>
                <div class="code-block" style="max-height:100px; font-size:11px;">${headersHtml}</div>
            </div>
            <div>
                <label style="font-size:11px; font-weight:600; text-transform:uppercase; color:var(--text-muted);">Response Payload Body</label>
                <div class="code-block" style="max-height:360px;"><pre>${escapeHtml(bodyFormatted)}</pre></div>
            </div>
        `;
    }

    function renderExplorerError(msg) {
        elements.badgeHttpStatus.textContent = 'Failed';
        elements.badgeHttpStatus.className = 'badge badge-danger';
        elements.badgeDuration.textContent = '0 ms';

        elements.explorerResponseContainer.innerHTML = `
            <div class="alert-box alert-warning">
                <strong>Execution Error:</strong> ${escapeHtml(msg)}
            </div>
        `;
    }

    function clearResponsePanel() {
        elements.badgeHttpStatus.textContent = 'Ready';
        elements.badgeHttpStatus.className = 'badge badge-muted';
        elements.badgeDuration.textContent = '0 ms';
        elements.explorerResponseContainer.innerHTML = `
            <div class="empty-state">
                <p>Configure parameters and click "Send Request" to inspect the live HTTP response.</p>
            </div>
        `;
    }

    // 5. Webhooks & Cryptographic Signature Calculator
    function bindWebhookEvents() {
        if (!elements.signatureVerifierForm) return;

        elements.signatureVerifierForm.addEventListener('submit', async (e) => {
            e.preventDefault();
            const payload = {
                secret: elements.sigSecret.value.trim(),
                payload: elements.sigPayload.value.trim(),
                signatureHeader: elements.sigHeader.value.trim() || null
            };

            try {
                const res = await fetch('/api/v1/integrations/docs/webhooks/verify-signature', {
                    method: 'POST',
                    headers: { 'Content-Type': 'application/json' },
                    body: JSON.stringify(payload)
                });
                const data = await res.json();
                if (data.success && data.data) {
                    const r = data.data;
                    elements.sigResultBox.style.display = 'block';
                    elements.sigResultBox.innerHTML = `
                        <div class="info-box mt-8">
                            <div style="display:flex; justify-content:space-between; align-items:center;">
                                <strong>Status:</strong>
                                <span class="badge ${r.valid ? 'badge-success' : 'badge-danger'}">
                                    ${r.valid ? 'VALID / MATCH' : 'INVALID MISMATCH'}
                                </span>
                            </div>
                            <div class="mt-8 text-xs font-mono" style="word-break:break-all;">
                                <strong>Computed:</strong> ${escapeHtml(r.computedSignature)}
                            </div>
                            <p class="text-xs text-muted mt-4">${escapeHtml(r.message)} (${r.payloadByteLength} raw bytes)</p>
                        </div>
                    `;
                }
            } catch (err) {
                elements.sigResultBox.style.display = 'block';
                elements.sigResultBox.innerHTML = `<div class="alert-box alert-warning">Verification failed: ${escapeHtml(err.message)}</div>`;
            }
        });
    }

    async function loadWebhookDocs() {
        try {
            const res = await fetch('/api/v1/integrations/docs/webhooks');
            if (!res.ok) return;
            const body = await res.json();
            if (body.success && body.data) {
                const doc = body.data;

                // Render Events Table
                if (elements.tableWebhookEventsBody && doc.supportedEvents) {
                    elements.tableWebhookEventsBody.innerHTML = doc.supportedEvents.map(ev => `
                        <tr>
                            <td><code>${escapeHtml(ev.eventType)}</code></td>
                            <td><span class="badge badge-info">${escapeHtml(ev.category)}</span></td>
                            <td>${escapeHtml(ev.description)}</td>
                            <td>
                                <button type="button" class="btn btn-secondary text-xs" onclick="alert(decodeURIComponent('${encodeURIComponent(ev.samplePayload)}'))">
                                    View Payload
                                </button>
                            </td>
                        </tr>
                    `).join('');
                }

                // Render Verification Snippets
                if (elements.webhookCodeSamplesContainer && doc.verificationCodeSamples) {
                    let samplesHtml = '';
                    for (const [lang, code] of Object.entries(doc.verificationCodeSamples)) {
                        samplesHtml += `
                            <div class="info-box mt-12">
                                <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:6px;">
                                    <strong>${escapeHtml(lang)} Verification</strong>
                                    <button class="btn btn-secondary text-xs" onclick="window.copyText(decodeURIComponent('${encodeURIComponent(code)}'))">Copy</button>
                                </div>
                                <div class="code-block"><pre>${escapeHtml(code)}</pre></div>
                            </div>
                        `;
                    }
                    elements.webhookCodeSamplesContainer.innerHTML = samplesHtml;
                }
            }
        } catch (e) {
            console.warn('Failed to load webhook docs:', e);
        }
    }

    // 6. Code Examples & SDKs
    async function loadCodeExamples() {
        try {
            const res = await fetch('/api/v1/integrations/docs/examples');
            if (!res.ok) return;
            const body = await res.json();
            if (body.success && Array.isArray(body.data) && elements.codeExamplesContainer) {
                elements.codeExamplesContainer.innerHTML = body.data.map(ex => `
                    <div class="doc-card">
                        <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:8px;">
                            <h3>${escapeHtml(ex.title)}</h3>
                            <button class="btn btn-secondary text-xs" onclick="window.copyText(decodeURIComponent('${encodeURIComponent(ex.code)}'))">Copy</button>
                        </div>
                        <p class="text-xs text-muted mb-8">${escapeHtml(ex.description)}</p>
                        <div class="code-block"><pre>${escapeHtml(ex.code)}</pre></div>
                    </div>
                `).join('');
            }
        } catch (e) {
            console.warn('Failed to load code examples:', e);
        }
    }

    // Clipboard copy helper
    window.copyText = function (text) {
        if (navigator.clipboard) {
            navigator.clipboard.writeText(text).then(() => {
                alert('Copied snippet to clipboard!');
            });
        }
    };

    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

})();
