import { EventGovernanceCenterAPI } from './api.js';

let eventsData = [];
let summaryData = null;
let validationData = null;

export async function initEventGovernanceCenter() {
  bindTabs();
  bindFilterEvents();
  bindDrawerEvents();
  bindCompatibilityEvents();
  await loadAllEventData();
}

function bindTabs() {
  const tabBtns = document.querySelectorAll('.events-tab-btn');
  tabBtns.forEach(btn => {
    btn.addEventListener('click', () => {
      tabBtns.forEach(b => b.classList.remove('active'));
      document.querySelectorAll('.events-tab-panel').forEach(p => p.classList.remove('active'));

      btn.classList.add('active');
      const target = document.getElementById(btn.getAttribute('data-tab'));
      if (target) target.classList.add('active');
    });
  });

  const refreshBtn = document.getElementById('btn-refresh-events');
  if (refreshBtn) {
    refreshBtn.addEventListener('click', async () => {
      refreshBtn.textContent = 'Refreshing...';
      refreshBtn.disabled = true;
      await loadAllEventData();
      refreshBtn.textContent = 'Refresh Registry';
      refreshBtn.disabled = false;
    });
  }
}

function bindFilterEvents() {
  const searchInput = document.getElementById('event-search-input');
  const domainFilter = document.getElementById('event-domain-filter');

  const applyFilters = () => {
    const term = (searchInput?.value || '').toLowerCase();
    const dom = domainFilter?.value || '';

    const filtered = eventsData.filter(e => {
      const matchTerm = e.eventCode.toLowerCase().includes(term) ||
                        e.eventName.toLowerCase().includes(term) ||
                        e.eventType.toLowerCase().includes(term);
      const matchDomain = !dom || e.owningDomain === dom;
      return matchTerm && matchDomain;
    });

    renderEventsTable(filtered);
  };

  if (searchInput) searchInput.addEventListener('input', applyFilters);
  if (domainFilter) domainFilter.addEventListener('change', applyFilters);
}

function bindDrawerEvents() {
  const overlay = document.getElementById('event-drawer-overlay');
  const drawer = document.getElementById('event-drawer');
  const closeBtn = document.getElementById('btn-close-event-drawer');

  const closeDrawer = () => {
    if (overlay) overlay.classList.remove('open');
    if (drawer) drawer.classList.remove('open');
  };

  if (closeBtn) closeBtn.addEventListener('click', closeDrawer);
  if (overlay) overlay.addEventListener('click', closeDrawer);
}

function bindCompatibilityEvents() {
  const btn = document.getElementById('btn-run-event-compat');
  const selector = document.getElementById('compat-event-selector');
  const resultCard = document.getElementById('compat-event-result-card');
  const resultBody = document.getElementById('compat-event-result-body');

  if (btn && selector) {
    btn.addEventListener('click', async () => {
      const eventType = selector.value;
      if (!eventType) return;

      btn.textContent = 'Analyzing...';
      btn.disabled = true;

      try {
        const res = await EventGovernanceCenterAPI.checkEventCompatibility(eventType);
        if (resultCard && resultBody) {
          resultCard.style.display = 'block';
          const badge = res.backwardCompatible ?
            '<span class="badge badge-implemented">BACKWARD ADDITIVE</span>' :
            '<span class="badge" style="background:#fee2e2; color:#b91c1c;">POTENTIAL INCOMPATIBILITY</span>';

          resultBody.innerHTML = `
            <div style="display:flex; justify-content:space-between; align-items:center; margin-bottom:1rem;">
              <div><strong>Event Type:</strong> <code>${res.eventType}</code> (Version: ${res.targetVersion})</div>
              ${badge}
            </div>
            <p><strong>Migration Advice:</strong> ${res.migrationAdvice}</p>
            <div style="margin-top:1rem;">
              <strong>Compatibility Invariants:</strong>
              <ul style="padding-left:1.25rem; color:#15803d; font-size:0.875rem;">
                ${(res.compatibilityAssertions || []).map(a => `<li>${a}</li>`).join('') || '<li>None</li>'}
              </ul>
            </div>
          `;
        }
      } catch (err) {
        console.error('Failed to analyze event compatibility:', err);
      } finally {
        btn.textContent = 'Analyze Compatibility';
        btn.disabled = false;
      }
    });
  }
}

async function loadAllEventData() {
  try {
    const [summary, events, validation] = await Promise.all([
      EventGovernanceCenterAPI.getSummary().catch(() => null),
      EventGovernanceCenterAPI.getAllEvents().catch(() => []),
      EventGovernanceCenterAPI.validateEventGovernance().catch(() => null)
    ]);

    summaryData = summary;
    eventsData = events;
    validationData = validation;

    renderOverview();
    renderEventsTable(eventsData);
    populateCompatSelector();
    renderValidationReport();
  } catch (err) {
    console.error('Failed to load event governance data:', err);
  }
}

function renderOverview() {
  if (!summaryData) return;

  const stratEl = document.getElementById('summary-strategy');
  const totalEventsEl = document.getElementById('summary-total-events');
  const implementedEventsEl = document.getElementById('summary-implemented-events');
  const plannedEventsEl = document.getElementById('summary-planned-events');
  const envelopeStandardEl = document.getElementById('summary-envelope-standard');
  const domainDistEl = document.getElementById('summary-domain-distribution');
  const policiesContainer = document.getElementById('summary-policies-container');

  if (stratEl) stratEl.textContent = summaryData.selectedStrategy || 'In-Process Event Bus';
  if (totalEventsEl) totalEventsEl.textContent = summaryData.totalEvents || '0';
  if (implementedEventsEl) implementedEventsEl.textContent = summaryData.implementedEvents || '0';
  if (plannedEventsEl) plannedEventsEl.textContent = summaryData.plannedEvents || '0';
  if (envelopeStandardEl) envelopeStandardEl.textContent = summaryData.envelopeStandard || 'EventEnvelope<T>';

  if (domainDistEl && summaryData.eventsByDomain) {
    domainDistEl.innerHTML = '';
    Object.entries(summaryData.eventsByDomain).forEach(([dom, count]) => {
      const card = document.createElement('div');
      card.style.background = '#f1f5f9';
      card.style.padding = '0.5rem 1rem';
      card.style.borderRadius = '6px';
      card.style.fontSize = '0.85rem';
      card.innerHTML = `<strong>${dom}</strong>: <span style="color:#0284c7;font-weight:bold;">${count}</span>`;
      domainDistEl.appendChild(card);
    });
  }

  if (policiesContainer && summaryData.governancePolicies) {
    policiesContainer.innerHTML = '';
    summaryData.governancePolicies.forEach(pol => {
      const item = document.createElement('div');
      item.className = 'safeguard-item';
      item.innerHTML = `<span class="safeguard-icon">&#10003;</span> <span>${pol}</span>`;
      policiesContainer.appendChild(item);
    });
  }
}

function renderEventsTable(events) {
  const tbody = document.getElementById('events-table-body');
  if (!tbody) return;
  tbody.innerHTML = '';

  if (!events || events.length === 0) {
    tbody.innerHTML = '<tr><td colspan="9" style="text-align: center; color: #64748b; padding: 1.5rem;">No events found</td></tr>';
    return;
  }

  events.forEach(e => {
    const tr = document.createElement('tr');
    const isImpl = e.lifecycleStatus === 'IMPLEMENTED';
    const statusBadge = isImpl ?
      '<span class="badge badge-implemented">IMPLEMENTED</span>' :
      '<span class="badge badge-planned">PLANNED</span>';

    tr.innerHTML = `
      <td><strong>${e.eventCode}</strong></td>
      <td>${e.eventName}</td>
      <td><code>${e.eventType}</code></td>
      <td><span style="font-size:0.75rem; background:#e2e8f0; padding:2px 6px; border-radius:4px;">${e.owningDomain}</span></td>
      <td><code>${e.producer}</code></td>
      <td><code>${e.topic}</code></td>
      <td><span style="font-size:0.8rem; font-weight:600; color:#475569;">${e.dataSensitivity}</span></td>
      <td>${statusBadge}</td>
      <td><button class="btn-view-event" data-code="${e.eventCode}" style="background:#0284c7; color:#fff; border:none; padding:4px 8px; border-radius:4px; font-size:0.75rem; cursor:pointer;">View</button></td>
    `;
    tbody.appendChild(tr);
  });

  tbody.querySelectorAll('.btn-view-event').forEach(btn => {
    btn.addEventListener('click', () => {
      const code = btn.getAttribute('data-code');
      openEventDrawer(code);
    });
  });
}

function openEventDrawer(code) {
  const e = eventsData.find(item => item.eventCode === code);
  if (!e) return;

  const overlay = document.getElementById('event-drawer-overlay');
  const drawer = document.getElementById('event-drawer');
  const title = document.getElementById('drawer-event-title');
  const body = document.getElementById('drawer-event-body');

  if (title) title.textContent = `${e.eventName} (${e.eventCode})`;
  if (body) {
    body.innerHTML = `
      <div class="info-block">
        <h4>Event Identification</h4>
        <p><strong>Canonical Event Type:</strong> <code>${e.eventType}</code></p>
        <p><strong>Schema Version:</strong> ${e.schemaVersion}</p>
        <p><strong>Owning Domain:</strong> ${e.owningDomain}</p>
        <p><strong>Aggregate Type:</strong> ${e.aggregateType}</p>
        <p><strong>Description:</strong> ${e.description}</p>
      </div>

      <div class="info-block">
        <h4>Producer & Routing</h4>
        <p><strong>Authoritative Producer:</strong> <code>${e.producer}</code></p>
        <p><strong>Authorized Consumers:</strong> ${(e.consumers || []).join(', ')}</p>
        <p><strong>Topic / Channel:</strong> <code>${e.topic}</code></p>
        <p><strong>Payload Binding Class:</strong> <code>${e.payloadClass}</code></p>
      </div>

      <div class="info-block">
        <h4>Delivery & Policy</h4>
        <p><strong>Delivery Requirement:</strong> ${e.deliveryRequirement}</p>
        <p><strong>Data Sensitivity:</strong> ${e.dataSensitivity}</p>
        <p><strong>Compatibility Policy:</strong> ${e.compatibilityPolicy}</p>
        <p><strong>Lifecycle Status:</strong> <strong>${e.lifecycleStatus}</strong></p>
      </div>
    `;
  }

  if (overlay) overlay.classList.add('open');
  if (drawer) drawer.classList.add('open');
}

function populateCompatSelector() {
  const selector = document.getElementById('compat-event-selector');
  if (!selector) return;
  selector.innerHTML = '';

  eventsData.forEach(e => {
    const opt = document.createElement('option');
    opt.value = e.eventType;
    opt.textContent = `${e.eventCode} - ${e.eventType}`;
    selector.appendChild(opt);
  });
}

function renderValidationReport() {
  if (!validationData) return;

  const badgeEl = document.getElementById('validation-badge');
  const invariantsEl = document.getElementById('verified-invariants-container');
  const warningsEl = document.getElementById('validation-warnings-container');

  if (badgeEl) {
    badgeEl.innerHTML = validationData.valid ?
      '<span class="badge" style="background:#dcfce7; color:#15803d; font-size:1rem; padding:6px 12px;">EVENT GOVERNANCE COMPLIANT</span>' :
      '<span class="badge" style="background:#fee2e2; color:#b91c1c; font-size:1rem; padding:6px 12px;">GOVERNANCE WARNINGS</span>';
  }

  if (invariantsEl && validationData.verifiedInvariants) {
    invariantsEl.innerHTML = '';
    validationData.verifiedInvariants.forEach(inv => {
      const item = document.createElement('div');
      item.className = 'safeguard-item';
      item.innerHTML = `<span class="safeguard-icon">&#10003;</span> <span>${inv}</span>`;
      invariantsEl.appendChild(item);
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
      warningsEl.innerHTML = '<span style="color:#10b981; font-size:0.875rem;">Zero active contract warnings or routing conflicts.</span>';
    }
  }
}

