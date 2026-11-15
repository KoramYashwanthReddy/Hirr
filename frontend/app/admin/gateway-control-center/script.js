import { GatewayControlCenterAPI } from './api.js';

let routesData = [];
let summaryData = null;
let rateLimitsData = [];
let httpSecurityData = null;
let validationData = null;

export async function initGatewayControlCenter() {
  bindTabs();
  bindFilterEvents();
  bindDrawerEvents();
  await loadAllGatewayData();
}

function bindTabs() {
  const tabBtns = document.querySelectorAll('.gateway-tab-btn');
  tabBtns.forEach(btn => {
    btn.addEventListener('click', () => {
      tabBtns.forEach(b => b.classList.remove('active'));
      document.querySelectorAll('.gateway-tab-panel').forEach(p => p.classList.remove('active'));

      btn.classList.add('active');
      const target = document.getElementById(btn.getAttribute('data-tab'));
      if (target) target.classList.add('active');
    });
  });

  const refreshBtn = document.getElementById('btn-refresh-gateway');
  if (refreshBtn) {
    refreshBtn.addEventListener('click', async () => {
      refreshBtn.textContent = 'Refreshing...';
      refreshBtn.disabled = true;
      await loadAllGatewayData();
      refreshBtn.textContent = 'Refresh Data';
      refreshBtn.disabled = false;
    });
  }
}

function bindFilterEvents() {
  const searchInput = document.getElementById('route-search-input');
  const groupFilter = document.getElementById('route-group-filter');

  const applyFilters = () => {
    const term = (searchInput?.value || '').toLowerCase();
    const group = groupFilter?.value || '';

    const filtered = routesData.filter(r => {
      const matchTerm = r.id.toLowerCase().includes(term) ||
                        r.name.toLowerCase().includes(term) ||
                        r.pathPattern.toLowerCase().includes(term);
      const matchGroup = !group || r.routeGroup === group;
      return matchTerm && matchGroup;
    });

    renderRoutesTable(filtered);
  };

  if (searchInput) searchInput.addEventListener('input', applyFilters);
  if (groupFilter) groupFilter.addEventListener('change', applyFilters);
}

function bindDrawerEvents() {
  const overlay = document.getElementById('gateway-route-drawer-overlay');
  const drawer = document.getElementById('gateway-route-drawer');
  const closeBtn = document.getElementById('btn-close-drawer');

  const closeDrawer = () => {
    if (overlay) overlay.classList.remove('open');
    if (drawer) drawer.classList.remove('open');
  };

  if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
  if (overlay) overlay.addEventListener('click', closeDrawer);
}

async function loadAllGatewayData() {
  try {
    const [summary, routes, rateLimits, httpSecurity, validation] = await Promise.all([
      GatewayControlCenterAPI.getSummary().catch(() => null),
      GatewayControlCenterAPI.getAllRoutes().catch(() => []),
      GatewayControlCenterAPI.getRateLimitingPolicies().catch(() => []),
      GatewayControlCenterAPI.getHttpSecurityPolicy().catch(() => null),
      GatewayControlCenterAPI.validateGatewayGovernance().catch(() => null)
    ]);

    summaryData = summary;
    routesData = routes;
    rateLimitsData = rateLimits;
    httpSecurityData = httpSecurity;
    validationData = validation;

    renderOverview();
    renderRoutesTable(routesData);
    renderRateLimitsTable();
    renderHttpSecurityPolicies();
    renderValidationReport();
  } catch (err) {
    console.error('Failed to load gateway data:', err);
  }
}

function renderOverview() {
  if (!summaryData) return;

  const modelEl = document.getElementById('summary-model');
  const totalRoutesEl = document.getElementById('summary-total-routes');
  const authRoutesEl = document.getElementById('summary-auth-routes');
  const publicRoutesEl = document.getElementById('summary-public-routes');
  const proxyRoutesEl = document.getElementById('summary-proxy-routes');
  const rateTiersEl = document.getElementById('summary-rate-tiers');
  const rationaleEl = document.getElementById('summary-rationale');
  const groupDistEl = document.getElementById('summary-group-distribution');

  if (modelEl) modelEl.textContent = summaryData.gatewayModel || 'In-App Monolith Gateway';
  if (totalRoutesEl) totalRoutesEl.textContent = summaryData.totalRoutes || '0';
  if (authRoutesEl) authRoutesEl.textContent = summaryData.authenticatedRoutes || '0';
  if (publicRoutesEl) publicRoutesEl.textContent = summaryData.publicRoutes || '0';
  if (proxyRoutesEl) proxyRoutesEl.textContent = summaryData.proxyRoutes || '0';
  if (rateTiersEl) rateTiersEl.textContent = summaryData.rateLimitTiersCount || '0';
  if (rationaleEl) rationaleEl.textContent = summaryData.rationale || 'Modular Monolith Gateway Architecture.';

  if (groupDistEl && summaryData.routesByGroup) {
    groupDistEl.innerHTML = '';
    Object.entries(summaryData.routesByGroup).forEach(([grp, count]) => {
      const card = document.createElement('div');
      card.style.background = '#f1f5f9';
      card.style.padding = '0.5rem 1rem';
      card.style.borderRadius = '6px';
      card.style.fontSize = '0.85rem';
      card.innerHTML = `<strong>${grp}</strong>: <span style="color:#0284c7;font-weight:bold;">${count}</span>`;
      groupDistEl.appendChild(card);
    });
  }
}

function renderRoutesTable(routes) {
  const tbody = document.getElementById('routes-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  if (!routes || routes.length === 0) {
    tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #64748b; padding: 1.5rem;">No routes found</td></tr>';
    return;
  }

  routes.forEach(route => {
    const tr = document.createElement('tr');
    const isProxy = route.targetType === 'REMOTE_REVERSE_PROXY';
    const targetBadge = isProxy ? '<span class="badge badge-proxy">REVERSE PROXY</span>' : '<span class="badge badge-in-process">IN PROCESS</span>';
    const authBadge = route.authRequired ? '<span class="badge badge-auth-req">AUTH REQUIRED</span>' : '<span class="badge badge-public">PUBLIC</span>';

    tr.innerHTML = `
      <td><strong>${route.id}</strong></td>
      <td>${route.name}</td>
      <td><code>${route.pathPattern}</code></td>
      <td><span style="font-size:0.75rem; background:#e2e8f0; padding:2px 6px; border-radius:4px;">${route.routeGroup}</span></td>
      <td>${targetBadge}</td>
      <td>${authBadge}</td>
      <td><span style="font-size:0.8rem; font-weight:600; color:#475569;">${route.rateLimitTier}</span></td>
      <td>${route.timeoutMs}ms</td>
      <td><button class="btn-view-route" data-id="${route.id}" style="background:#0284c7; color:#fff; border:none; padding:4px 8px; border-radius:4px; font-size:0.75rem; cursor:pointer;">View</button></td>
    `;
    tbody.appendChild(tr);
  });

  tbody.querySelectorAll('.btn-view-route').forEach(btn => {
    btn.addEventListener('click', () => {
      const id = btn.getAttribute('data-id');
      openRouteDrawer(id);
    });
  });
}

function openRouteDrawer(id) {
  const route = routesData.find(r => r.id === id);
  if (!route) return;

  const overlay = document.getElementById('gateway-route-drawer-overlay');
  const drawer = document.getElementById('gateway-route-drawer');
  const title = document.getElementById('drawer-route-title');
  const body = document.getElementById('drawer-route-body');

  if (title) title.textContent = `${route.name} (${route.id})`;
  if (body) {
    body.innerHTML = `
      <div class="policy-block">
        <h4>Route Specifications</h4>
        <p><strong>Path Pattern:</strong> <code>${route.pathPattern}</code></p>
        <p><strong>Route Group:</strong> ${route.routeGroup}</p>
        <p><strong>Target Type:</strong> ${route.targetType}</p>
        <p><strong>Destination:</strong> <code>${route.targetDestination}</code></p>
        <p><strong>Description:</strong> ${route.description}</p>
      </div>

      <div class="policy-block">
        <h4>Access & Security Controls</h4>
        <p><strong>Authentication Required:</strong> ${route.authRequired ? 'Yes (JWT Context)' : 'No (Public Access)'}</p>
        <p><strong>Allowed Roles:</strong> ${route.allowedRoles && route.allowedRoles.length > 0 ? route.allowedRoles.join(', ') : 'Any / Authenticated'}</p>
        <p><strong>Allowed HTTP Methods:</strong> ${route.allowedMethods ? route.allowedMethods.join(', ') : 'ALL'}</p>
        <p><strong>Internal Ingress Only:</strong> ${route.internalOnly ? 'Yes (Restricted)' : 'No (External)'}</p>
      </div>

      <div class="policy-block">
        <h4>Resilience & Throttling</h4>
        <p><strong>Rate Limit Tier:</strong> ${route.rateLimitTier} (${route.rateLimitRps} RPS)</p>
        <p><strong>Gateway Timeout:</strong> ${route.timeoutMs}ms</p>
        <p><strong>Route State:</strong> <span style="color:${route.enabled ? '#10b981' : '#ef4444'}; font-weight:bold;">${route.enabled ? 'ACTIVE' : 'DISABLED'}</span></p>
      </div>
    `;
  }

  if (overlay) overlay.classList.add('open');
  if (drawer) drawer.classList.add('open');
}

function renderRateLimitsTable() {
  const tbody = document.getElementById('rate-limits-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  rateLimitsData.forEach(tier => {
    const tr = document.createElement('tr');
    tr.innerHTML = `
      <td><strong>${tier.tierName}</strong></td>
      <td><span style="font-weight:700; color:#0284c7;">${tier.requestsPerMinute} RPM</span></td>
      <td>${tier.burstCapacity} burst</td>
      <td><code>${tier.keyStrategy}</code></td>
      <td style="color:#64748b;">${tier.description}</td>
    `;
    tbody.appendChild(tr);
  });
}

function renderHttpSecurityPolicies() {
  if (!httpSecurityData) return;

  const strippedList = document.getElementById('stripped-headers-list');
  const traceList = document.getElementById('trace-headers-list');
  const ssrfStatus = document.getElementById('ssrf-policy-status');

  if (strippedList && httpSecurityData.stripUntrustedHeaders) {
    strippedList.innerHTML = '';
    httpSecurityData.stripUntrustedHeaders.forEach(h => {
      const li = document.createElement('li');
      li.innerHTML = `<code>${h}</code> (Stripped)`;
      strippedList.appendChild(li);
    });
  }

  if (traceList && httpSecurityData.preservedTraceHeaders) {
    traceList.innerHTML = '';
    httpSecurityData.preservedTraceHeaders.forEach(h => {
      const li = document.createElement('li');
      li.innerHTML = `<code>${h}</code> (Propagated)`;
      traceList.appendChild(li);
    });
  }

  if (ssrfStatus) {
    ssrfStatus.innerHTML = `
      <p style="margin:0 0 0.5rem; color:#15803d; font-weight:600;">Enforce Whitelisted Destination Schemes: ENABLED</p>
      <p style="margin:0; font-size:0.85rem; color:#64748b;"><strong>Blocked Destination Ranges:</strong> <code>${(httpSecurityData.blockedIpRanges || []).join(', ')}</code></p>
    `;
  }
}

function renderValidationReport() {
  if (!validationData) return;

  const badgeEl = document.getElementById('validation-badge');
  const safeguardsEl = document.getElementById('verified-safeguards-container');
  const warningsEl = document.getElementById('validation-warnings-container');

  if (badgeEl) {
    badgeEl.innerHTML = validationData.valid ?
      '<span class="badge" style="background:#dcfce7; color:#15803d; font-size:1rem; padding:6px 12px;">GATEWAY COMPLIANT</span>' :
      '<span class="badge" style="background:#fee2e2; color:#b91c1c; font-size:1rem; padding:6px 12px;">COMPLIANCE ISSUES</span>';
  }

  if (safeguardsEl && validationData.verifiedSafeguards) {
    safeguardsEl.innerHTML = '';
    validationData.verifiedSafeguards.forEach(sg => {
      const item = document.createElement('div');
      item.className = 'safeguard-item';
      item.innerHTML = `<span class="safeguard-icon">&#10003;</span> <span>${sg}</span>`;
      safeguardsEl.appendChild(item);
    });
  }

  if (warningsEl) {
    warningsEl.innerHTML = '';
    if (validationData.warningMessages && validationData.warningMessages.length > 0) {
      validationData.warningMessages.forEach(w => {
        const div = document.createElement('div');
        div.style.color = '#d97706';
        div.style.padding = '0.25rem 0';
        div.style.fontSize = '0.875rem';
        div.innerHTML = `&#9888; ${w}`;
        warningsEl.appendChild(div);
      });
    } else {
      warningsEl.innerHTML = '<span style="color:#10b981; font-size:0.875rem;">Zero active warnings or route conflicts detected.</span>';
    }
  }
}

