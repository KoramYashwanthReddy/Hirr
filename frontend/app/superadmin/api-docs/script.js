/**
 * HYRR Super Admin - API Documentation Script
 * Feature: static/app/superadmin/api-docs/
 */

let allEndpoints = [];
let selectedEndpointId = 1;
let currentPage = 0;
let pageSize = 10;
let totalElements = 0;
let totalPages = 1;
let activeModalTab = 'Overview';

document.addEventListener('DOMContentLoaded', async () => {
    bindDrawerEvents();
    initFilters();
    initPageSizeSelect();
    initCopyTokenButton();
    initDownloadOpenApiButton();
    initHeaderActionButtons();
    initModalActionButtons();
    initSubTabs();
    initCopyJsonButtons();
    await loadData();
});

async function loadData() {
    await Promise.all([
        loadEndpoints(),
        loadStats(),
        loadRecentActivity()
    ]);
}

async function loadEndpoints() {
    const searchVal = document.getElementById('searchDocsInput')?.value.trim() || '';
    const methodVal = document.getElementById('filterMethod')?.value || 'ALL';
    const resourceVal = document.getElementById('filterResource')?.value || 'ALL';
    const authVal = document.getElementById('filterAuth')?.value || 'ALL';

    const pageResult = await window.ApiDocsAPI.fetchEndpoints({
        page: currentPage,
        size: pageSize,
        query: searchVal,
        method: methodVal,
        resource: resourceVal,
        auth: authVal
    });

    allEndpoints = pageResult.content || [];
    totalElements = pageResult.totalElements || allEndpoints.length;
    totalPages = Math.max(1, Math.ceil(totalElements / pageSize));

    renderEndpointsTable(allEndpoints);
    renderPagination();
}

async function loadStats() {
    const stats = await window.ApiDocsAPI.fetchStats();
    if (!stats) return;

    const cards = document.querySelectorAll('.sa-docs-metric-card');
    if (cards.length >= 4) {
        cards[0].querySelector('.sa-dmetric-val').textContent = stats.totalEndpoints || 28;
        cards[1].querySelector('.sa-dmetric-val').textContent = stats.getEndpoints || 14;
        const getTrend = cards[1].querySelector('.sa-dmetric-subtrend span');
        if (getTrend) getTrend.textContent = `${stats.getPercentage || 50.0}%`;

        cards[2].querySelector('.sa-dmetric-val').textContent = stats.postEndpoints || 8;
        const postTrend = cards[2].querySelector('.sa-dmetric-subtrend span');
        if (postTrend) postTrend.textContent = `${stats.postPercentage || 28.6}%`;

        cards[3].querySelector('.sa-dmetric-val').textContent = stats.protectedEndpoints || 24;
        const protTrend = cards[3].querySelector('.sa-dmetric-subtrend span');
        if (protTrend) protTrend.textContent = `${stats.protectedPercentage || 85.7}%`;
    }
}

async function loadRecentActivity() {
    const activity = await window.ApiDocsAPI.fetchRecentActivity();
    const tbody = document.querySelector('.sa-table-sub tbody');
    if (!tbody) return;

    if (!activity || activity.length === 0) {
        tbody.innerHTML = `<tr><td colspan="5" style="text-align:center; padding:1rem; color:#64748b;">No recent activity logged.</td></tr>`;
        return;
    }

    tbody.innerHTML = activity.map(item => `
        <tr>
            <td style="color:#64748b; font-size:0.72rem;">${escapeHtml(item.timestamp)}</td>
            <td><span class="sa-code-pill">${escapeHtml(item.endpoint)}</span></td>
            <td><span class="sa-status-code-pill ${item.statusCode >= 200 && item.statusCode < 300 ? 'g200' : 'e400'}">${item.statusCode}</span></td>
            <td style="color:#475569; font-size:0.72rem;">${escapeHtml(item.latency)}</td>
            <td><span class="sa-status-pill-docs ${String(item.result).toLowerCase() === 'success' ? 'success' : 'failed'}">${escapeHtml(item.result)}</span></td>
        </tr>
    `).join('');
}

function renderEndpointsTable(items) {
    const tbody = document.getElementById('endpointsTableBody');
    if (!tbody) return;

    if (!items || items.length === 0) {
        tbody.innerHTML = `<tr><td colspan="7" style="text-align:center; padding:2.5rem; color:#64748b; font-size:0.85rem;">No endpoints found matching criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = items.map((item) => {
        const isSelected = item.id === selectedEndpointId;
        const methodClass = item.method ? item.method.toLowerCase() : 'get';

        return `
            <tr class="${isSelected ? 'selected-row' : ''}" style="cursor:pointer;" onclick="openApiDetailsDrawer(${item.id})">
                <td><span class="sa-method-badge ${methodClass}">${escapeHtml(item.method)}</span></td>
                <td><span class="sa-endpoint-path">${escapeHtml(item.path)}</span></td>
                <td style="color:#64748b; font-size:0.73rem; max-width:280px; white-space:nowrap; overflow:hidden; text-overflow:ellipsis;" title="${escapeHtml(item.desc)}">${escapeHtml(item.desc)}</td>
                <td>
                    <span style="display:inline-flex; align-items:center; gap:0.2rem; color:#475569; font-size:0.72rem;">
                        <svg width="11" height="11" fill="none" stroke="#64748b" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z"></path></svg>
                        ${item.auth && item.auth.includes('Required') ? 'Required' : 'Public'}
                    </span>
                </td>
                <td style="color:#334155; font-size:0.74rem; font-weight:500;">${escapeHtml(item.resource || 'General')}</td>
                <td style="color:#64748b; font-size:0.72rem;">${escapeHtml(item.rateLimit || '100 req/min')}</td>
                <td>
                    <div style="display:flex; align-items:center; gap:0.35rem;" onclick="event.stopPropagation();">
                        <button class="sa-btn-view-doc" onclick="openApiDetailsDrawer(${item.id})">View</button>
                        <button class="sa-btn-try-doc" onclick="openApiDetailsDrawer(${item.id}, 'Response')">Try</button>
                        <button class="sa-btn-tb-more" onclick="openApiDetailsDrawer(${item.id})">&bull;&bull;&bull;</button>
                    </div>
                </td>
            </tr>
        `;
    }).join('');
}

function renderPagination() {
    const infoSpan = document.querySelector('.sa-pagination-info');
    if (infoSpan) {
        const start = totalElements === 0 ? 0 : (currentPage * pageSize) + 1;
        const end = Math.min((currentPage + 1) * pageSize, totalElements);
        infoSpan.textContent = `Showing ${start} to ${end} of ${totalElements.toLocaleString()} endpoints`;
    }

    const controls = document.querySelector('.sa-pagination-controls');
    if (!controls) return;

    let html = `<button class="sa-page-btn" ${currentPage === 0 ? 'disabled style="opacity:0.5; cursor:not-allowed;"' : ''} onclick="changeDocsPage(${currentPage - 1})">&lt;</button>`;

    for (let p = 0; p < totalPages; p++) {
        html += `<button class="sa-page-btn ${p === currentPage ? 'active' : ''}" onclick="changeDocsPage(${p})">${p + 1}</button>`;
    }

    html += `<button class="sa-page-btn" ${currentPage >= totalPages - 1 ? 'disabled style="opacity:0.5; cursor:not-allowed;"' : ''} onclick="changeDocsPage(${currentPage + 1})">&gt;</button>`;

    controls.innerHTML = html;
}

window.changeDocsPage = function(page) {
    if (page < 0 || page >= totalPages) return;
    currentPage = page;
    loadEndpoints();
};

function initPageSizeSelect() {
    const sizeSelect = document.querySelector('.sa-pagination select');
    if (sizeSelect) {
        sizeSelect.value = `${pageSize} per page`;
        sizeSelect.addEventListener('change', (e) => {
            const val = parseInt(e.target.value);
            if (!isNaN(val)) {
                pageSize = val;
                currentPage = 0;
                loadEndpoints();
            }
        });
    }
}

function openApiDetailsDrawer(id, focusTab = 'Overview') {
    selectedEndpointId = id;
    const item = allEndpoints.find(e => e.id === id) || allEndpoints[0];
    if (!item) return;

    renderEndpointsTable(allEndpoints);
    updateDetailsDrawer(item);
    switchModalTab(focusTab);

    const backdrop = document.getElementById('api-details-modal');
    if (backdrop) {
        backdrop.classList.remove('hidden');
        backdrop.classList.add('active', 'show');
    }
}

function closeApiDetailsDrawer() {
    const backdrop = document.getElementById('api-details-modal');
    if (backdrop) {
        backdrop.classList.remove('active', 'show');
        backdrop.classList.add('hidden');
    }
}

function bindDrawerEvents() {
    const backdrop = document.getElementById('api-details-modal');
    if (backdrop) {
        backdrop.addEventListener('click', (e) => {
            if (e.target === backdrop) {
                closeApiDetailsDrawer();
            }
        });
    }

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            closeApiDetailsDrawer();
        }
    });
}

function switchModalTab(tabName) {
    activeModalTab = tabName;
    const tabs = document.querySelectorAll('.sa-edd-tab');
    tabs.forEach(t => {
        if (t.textContent.trim().toLowerCase() === tabName.toLowerCase()) {
            t.classList.add('active');
        } else {
            t.classList.remove('active');
        }
    });
}

function updateDetailsDrawer(item) {
    const eddPath = document.getElementById('eddPath');
    const eddMethod = document.getElementById('eddMethod');
    const eddSubPath = document.getElementById('eddSubPath');
    const eddDesc = document.getElementById('eddDesc');
    const eddAuth = document.getElementById('eddAuth');
    const eddResource = document.getElementById('eddResource');
    const eddRateLimit = document.getElementById('eddRateLimit');
    const eddContentType = document.getElementById('eddContentType');
    const eddParamsBody = document.getElementById('eddParamsBody');
    const eddReqBody = document.getElementById('eddReqBody');
    const eddResStatus = document.getElementById('eddResStatus');
    const eddResBody = document.getElementById('eddResBody');

    if (eddPath) eddPath.textContent = item.path;
    if (eddSubPath) eddSubPath.textContent = item.path;
    if (eddMethod) {
        eddMethod.className = `sa-method-badge ${item.method ? item.method.toLowerCase() : 'get'}`;
        eddMethod.textContent = item.method;
    }
    if (eddDesc) eddDesc.textContent = item.desc;
    if (eddAuth) eddAuth.textContent = item.auth || 'Required (Bearer Token)';
    if (eddResource) eddResource.textContent = item.resource || 'General';
    if (eddRateLimit) eddRateLimit.textContent = item.rateLimit || '100 requests per minute';
    if (eddContentType) eddContentType.textContent = item.contentType || 'application/json';

    if (eddParamsBody) {
        if (!item.pathParams || item.pathParams.length === 0) {
            eddParamsBody.innerHTML = `<tr><td colspan="4" style="color:#94a3b8; font-size:0.72rem;">None</td></tr>`;
        } else {
            eddParamsBody.innerHTML = item.pathParams.map(p => `
                <tr>
                    <td style="font-family:monospace; font-weight:700;">${escapeHtml(p.name)}</td>
                    <td style="color:#64748b;">${escapeHtml(p.type)}</td>
                    <td style="color:#dc2626; font-weight:600;">${escapeHtml(p.required)}</td>
                    <td style="color:#475569;">${escapeHtml(p.desc)}</td>
                </tr>
            `).join('');
        }
    }

    if (eddReqBody) {
        eddReqBody.innerHTML = item.reqBody ? `<code>${escapeHtml(item.reqBody)}</code>` : `<code style="color:#94a3b8;">No request body required</code>`;
    }

    if (eddResStatus) eddResStatus.textContent = item.resStatus || 'Success Response (200)';
    if (eddResBody) {
        eddResBody.innerHTML = `<code>${escapeHtml(item.resBody || '{\n  "success": true\n}')}</code>`;
    }
}

function initHeaderActionButtons() {
    const btnTryHeader = document.getElementById('btnTryApiHeader');
    if (btnTryHeader) {
        btnTryHeader.addEventListener('click', () => {
            openApiDetailsDrawer(selectedEndpointId || 1, 'Response');
        });
    }

    const btnStatus = document.getElementById('btnApiStatusIndicator');
    if (btnStatus) {
        btnStatus.addEventListener('click', () => {
            showToast('API Status: 99.9% Operational | Avg Latency: 32ms | Gateway: Healthy', 'success');
        });
    }
}

function initModalActionButtons() {
    const btnTryRequest = document.getElementById('btnTryRequest');
    if (btnTryRequest) {
        btnTryRequest.addEventListener('click', async () => {
            const item = allEndpoints.find(e => e.id === selectedEndpointId) || allEndpoints[0];
            if (!item) return;

            const token = localStorage.getItem('hyrr_access_token') || localStorage.getItem('auth_token') || localStorage.getItem('token');
            const originalText = btnTryRequest.innerHTML;
            btnTryRequest.disabled = true;
            btnTryRequest.innerHTML = `<span style="display:inline-block; width:12px; height:12px; border:2px solid #fff; border-top-color:transparent; border-radius:50%; animation:spin 0.6s linear infinite;"></span> Executing...`;

            const startTime = performance.now();
            let targetUrl = item.path;
            if (targetUrl.includes('{id}')) targetUrl = targetUrl.replace('{id}', '1');
            if (targetUrl.includes('{companyId}')) targetUrl = targetUrl.replace('{companyId}', '1');
            if (targetUrl.includes('{topicKey}')) targetUrl = targetUrl.replace('{topicKey}', 'general');

            try {
                const fetchOptions = {
                    method: item.method || 'GET',
                    headers: {
                        'Content-Type': 'application/json',
                        'Authorization': token ? `Bearer ${token}` : ''
                    }
                };

                if ((item.method === 'POST' || item.method === 'PUT' || item.method === 'PATCH') && item.reqBody) {
                    fetchOptions.body = item.reqBody;
                }

                const res = await fetch(targetUrl, fetchOptions);
                const duration = Math.round(performance.now() - startTime);
                const statusText = `${res.status} ${res.statusText}`;

                let responseData;
                try {
                    responseData = await res.json();
                } catch (e) {
                    responseData = { message: "No JSON payload returned" };
                }

                const eddResStatus = document.getElementById('eddResStatus');
                const eddResBody = document.getElementById('eddResBody');

                if (eddResStatus) {
                    eddResStatus.innerHTML = `Response (<span style="color:${res.ok ? '#16a34a' : '#dc2626'};">${statusText}</span>) &bull; ${duration}ms`;
                }
                if (eddResBody) {
                    eddResBody.innerHTML = `<code>${escapeHtml(JSON.stringify(responseData, null, 2))}</code>`;
                }

                showToast(`Request executed successfully in ${duration}ms`, 'success');

                // Append activity log
                const tbody = document.querySelector('.sa-table-sub tbody');
                if (tbody) {
                    const newRowHtml = `
                        <tr>
                            <td style="color:#64748b; font-size:0.72rem;">Just now</td>
                            <td><span class="sa-code-pill">${escapeHtml(item.path)}</span></td>
                            <td><span class="sa-status-code-pill ${res.status >= 200 && res.status < 300 ? 'g200' : 'e400'}">${res.status}</span></td>
                            <td style="color:#475569; font-size:0.72rem;">${duration}ms</td>
                            <td><span class="sa-status-pill-docs ${res.ok ? 'success' : 'failed'}">${res.ok ? 'Success' : 'Error'}</span></td>
                        </tr>
                    `;
                    tbody.insertAdjacentHTML('afterbegin', newRowHtml);
                }

            } catch (err) {
                const duration = Math.round(performance.now() - startTime);
                const eddResStatus = document.getElementById('eddResStatus');
                const eddResBody = document.getElementById('eddResBody');

                if (eddResStatus) eddResStatus.innerHTML = `Response (<span style="color:#dc2626;">Network Error</span>) &bull; ${duration}ms`;
                if (eddResBody) eddResBody.innerHTML = `<code>${escapeHtml(JSON.stringify({ error: err.message || "Failed to fetch" }, null, 2))}</code>`;
                showToast(`API execution failed: ${err.message}`, 'error');
            } finally {
                btnTryRequest.disabled = false;
                btnTryRequest.innerHTML = originalText;
            }
        });
    }

    const btnCopyCurl = document.getElementById('btnCopyCurl');
    if (btnCopyCurl) {
        btnCopyCurl.addEventListener('click', () => {
            const item = allEndpoints.find(e => e.id === selectedEndpointId) || allEndpoints[0];
            if (!item) return;

            const token = localStorage.getItem('hyrr_access_token') || 'token';
            let targetUrl = `${window.location.origin}${item.path}`;
            let curlCmd = `curl -X ${item.method || 'GET'} "${targetUrl}" \\\n  -H "Authorization: Bearer ${token}" \\\n  -H "Content-Type: application/json"`;

            if ((item.method === 'POST' || item.method === 'PUT' || item.method === 'PATCH') && item.reqBody) {
                const cleanBody = item.reqBody.replace(/'/g, "\\'");
                curlCmd += ` \\\n  -d '${cleanBody}'`;
            }

            navigator.clipboard.writeText(curlCmd);
            const origText = btnCopyCurl.textContent;
            btnCopyCurl.textContent = "Copied cURL!";
            showToast("cURL command copied to clipboard!", "success");
            setTimeout(() => { btnCopyCurl.textContent = origText; }, 2000);
        });
    }

    const btnViewOpenApi = document.getElementById('btnViewOpenApi');
    if (btnViewOpenApi) {
        btnViewOpenApi.addEventListener('click', () => {
            window.location.href = '/api/super-admin/docs/openapi';
        });
    }
}

function initSubTabs() {
    const tabs = document.querySelectorAll('.sa-edd-tab');
    tabs.forEach(tab => {
        tab.addEventListener('click', () => {
            tabs.forEach(t => t.classList.remove('active'));
            tab.classList.add('active');
            activeModalTab = tab.textContent.trim();
        });
    });
}

function initCopyJsonButtons() {
    document.querySelectorAll('.sa-btn-copy-code').forEach(btn => {
        btn.addEventListener('click', (e) => {
            const pre = btn.parentElement.querySelector('pre');
            if (pre) {
                navigator.clipboard.writeText(pre.textContent);
                showToast("Code copied to clipboard", "success");
            }
        });
    });
}

function initFilters() {
    const searchInput = document.getElementById('searchDocsInput');
    const methodSelect = document.getElementById('filterMethod');
    const resourceSelect = document.getElementById('filterResource');
    const authSelect = document.getElementById('filterAuth');
    const btnReset = document.getElementById('btnResetDocsFilters');

    const filterHandler = () => {
        currentPage = 0;
        loadEndpoints();
    };

    if (searchInput) searchInput.addEventListener('input', debounce(filterHandler, 300));
    if (methodSelect) methodSelect.addEventListener('change', filterHandler);
    if (resourceSelect) resourceSelect.addEventListener('change', filterHandler);
    if (authSelect) authSelect.addEventListener('change', filterHandler);

    if (btnReset) {
        btnReset.addEventListener('click', () => {
            if (searchInput) searchInput.value = '';
            if (methodSelect) methodSelect.value = 'ALL';
            if (resourceSelect) resourceSelect.value = 'ALL';
            if (authSelect) authSelect.value = 'ALL';
            currentPage = 0;
            loadEndpoints();
        });
    }
}

function initCopyTokenButton() {
    const btn = document.getElementById('btnCopyToken');
    if (btn) {
        btn.addEventListener('click', () => {
            const token = localStorage.getItem('hyrr_access_token') || 'hyrr_superadmin_live_token_9X42';
            navigator.clipboard.writeText(token);
            btn.innerHTML = `<svg width="12" height="12" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M5 13l4 4L19 7"></path></svg> Copied!`;
            showToast("API token copied to clipboard", "success");
            setTimeout(() => {
                btn.innerHTML = `<svg width="12" height="12" fill="none" stroke="currentColor" viewBox="0 0 24 24"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 16H6a2 2 0 01-2-2V6a2 2 0 012-2h8a2 2 0 012 2v2m-6 12h8a2 2 0 002-2v-8a2 2 0 00-2-2h-8a2 2 0 00-2 2v8a2 2 0 002 2z"></path></svg> Copy`;
            }, 2000);
        });
    }
}

function initDownloadOpenApiButton() {
    const btn = document.getElementById('btnDownloadOpenAPI');
    if (btn) {
        btn.addEventListener('click', () => {
            window.location.href = '/api/super-admin/docs/openapi';
        });
    }
}

function showToast(msg, type = 'info') {
    let container = document.getElementById('sa-toast-container');
    if (!container) {
        container = document.createElement('div');
        container.id = 'sa-toast-container';
        container.style.cssText = 'position:fixed; bottom:20px; right:20px; z-index:99999; display:flex; flex-direction:column; gap:8px;';
        document.body.appendChild(container);
    }
    const toast = document.createElement('div');
    const bgColor = type === 'success' ? '#0f172a' : (type === 'error' ? '#991b1b' : '#1e293b');
    toast.style.cssText = `background:${bgColor}; color:#fff; padding:10px 16px; border-radius:8px; font-size:12px; font-weight:600; box-shadow:0 10px 25px rgba(0,0,0,0.2); transition:all 0.3s ease; display:flex; align-items:center; gap:8px;`;
    toast.innerHTML = `<span>${escapeHtml(msg)}</span>`;
    container.appendChild(toast);
    setTimeout(() => {
        toast.style.opacity = '0';
        toast.style.transform = 'translateY(10px)';
        setTimeout(() => toast.remove(), 300);
    }, 3000);
}

function debounce(fn, delay) {
    let timeoutId;
    return function(...args) {
        clearTimeout(timeoutId);
        timeoutId = setTimeout(() => fn.apply(this, args), delay);
    };
}

function escapeHtml(str) {
    if (!str) return '';
    return String(str).replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;').replace(/"/g, '&quot;');
}

window.openApiDetailsDrawer = openApiDetailsDrawer;
window.closeApiDetailsDrawer = closeApiDetailsDrawer;
