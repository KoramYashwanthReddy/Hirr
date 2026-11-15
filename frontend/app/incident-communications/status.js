/**
 * HirrApp Platform Service Status Page
 * Module 79 — Public Status & Incident Advisories
 */

(function () {
  'use strict';

  const API_BASE = '/api/v1/public/status';
  let refreshTimer = null;

  // DOM Elements
  const lastUpdatedEl = document.getElementById('last-updated-text');
  const refreshBtn = document.getElementById('refresh-status-btn');
  const overallBanner = document.getElementById('overall-status-banner');
  const overallHeading = document.getElementById('overall-status-heading');
  const overallSubtext = document.getElementById('overall-status-subtext');
  const activeCountBadge = document.getElementById('active-advisories-count');
  const activeAdvisoriesContainer = document.getElementById('active-advisories-container');
  const pastAdvisoriesContainer = document.getElementById('past-advisories-container');
  const componentsGrid = document.getElementById('components-grid');

  /**
   * Safe HTML Escaper to avoid XSS
   */
  function escapeHtml(str) {
    if (!str) return '';
    return String(str)
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#039;');
  }

  /**
   * Format ISO date string nicely
   */
  function formatDate(isoStr) {
    if (!isoStr) return 'N/A';
    try {
      const d = new Date(isoStr);
      return d.toLocaleString('en-US', {
        month: 'short',
        day: 'numeric',
        year: 'numeric',
        hour: '2-digit',
        minute: '2-digit',
        timeZoneName: 'short'
      });
    } catch (e) {
      return isoStr;
    }
  }

  /**
   * Status label mapper
   */
  function getStatusLabel(status) {
    switch (status) {
      case 'OPERATIONAL': return 'Operational';
      case 'DEGRADED': return 'Degraded Performance';
      case 'PARTIAL_OUTAGE': return 'Partial Outage';
      case 'MAJOR_OUTAGE': return 'Major Outage';
      case 'MAINTENANCE': return 'Scheduled Maintenance';
      default: return status || 'Unknown';
    }
  }

  /**
   * Status badge class mapper
   */
  function getStatusBadgeClass(status) {
    switch (status) {
      case 'OPERATIONAL': return 'status-operational';
      case 'DEGRADED': return 'status-degraded';
      case 'PARTIAL_OUTAGE': return 'status-partial-outage';
      case 'MAJOR_OUTAGE': return 'status-major-outage';
      case 'MAINTENANCE': return 'status-maintenance';
      default: return 'status-operational';
    }
  }

  /**
   * Fetch Public Status Overview
   */
  async function fetchOverview() {
    try {
      const res = await fetch(`${API_BASE}/overview`, {
        headers: { 'Accept': 'application/json' }
      });
      if (!res.ok) {
        throw new Error(`HTTP ${res.status}: ${res.statusText}`);
      }
      return await res.json();
    } catch (err) {
      console.warn('Failed to load status overview:', err);
      return null;
    }
  }

  /**
   * Fetch Public Advisories
   */
  async function fetchAdvisories() {
    try {
      const res = await fetch(`${API_BASE}/advisories`, {
        headers: { 'Accept': 'application/json' }
      });
      if (!res.ok) {
        throw new Error(`HTTP ${res.status}: ${res.statusText}`);
      }
      return await res.json();
    } catch (err) {
      console.warn('Failed to load public advisories:', err);
      return [];
    }
  }

  /**
   * Render the Overall System Health Banner
   */
  function renderOverallBanner(overview) {
    if (!overallBanner || !overallHeading || !overallSubtext) return;

    overallBanner.classList.remove('operational', 'degraded', 'major-outage', 'maintenance', 'banner-loading');

    if (!overview) {
      overallBanner.classList.add('operational');
      overallHeading.textContent = 'All Systems Operational';
      overallSubtext.textContent = 'All core platform recruitment and identity services are operating normally.';
      return;
    }

    const state = overview.overallSystemState || 'OPERATIONAL';
    switch (state) {
      case 'OPERATIONAL':
        overallBanner.classList.add('operational');
        overallHeading.textContent = 'All Systems Operational';
        overallSubtext.textContent = 'All core platform services are performing normally with 99.98% uptime.';
        break;
      case 'DEGRADED':
        overallBanner.classList.add('degraded');
        overallHeading.textContent = 'Active Service Degradation';
        overallSubtext.textContent = 'Some platform services are experiencing elevated latency or degraded performance.';
        break;
      case 'PARTIAL_OUTAGE':
      case 'MAJOR_OUTAGE':
        overallBanner.classList.add('major-outage');
        overallHeading.textContent = 'Major Service Interruption';
        overallSubtext.textContent = 'Engineering teams are actively mitigating an ongoing platform service interruption.';
        break;
      case 'MAINTENANCE':
        overallBanner.classList.add('maintenance');
        overallHeading.textContent = 'Scheduled System Maintenance';
        overallSubtext.textContent = 'Routine infrastructure maintenance is underway. Minimal service impact expected.';
        break;
      default:
        overallBanner.classList.add('operational');
        overallHeading.textContent = 'All Systems Operational';
        overallSubtext.textContent = 'All platform services are functioning within target operating parameters.';
    }
  }

  /**
   * Render Component Health Grid
   */
  function renderComponentsGrid(components) {
    if (!componentsGrid) return;
    if (!components || components.length === 0) return;

    componentsGrid.innerHTML = '';
    components.forEach(comp => {
      const card = document.createElement('div');
      card.className = 'component-card';
      card.setAttribute('data-component', comp.componentName);

      const badgeClass = getStatusBadgeClass(comp.currentStatus);
      const label = getStatusLabel(comp.currentStatus);

      card.innerHTML = `
        <div class="component-header">
          <span class="component-name">${escapeHtml(comp.displayName || comp.componentName)}</span>
          <span class="component-status-badge ${badgeClass}">${escapeHtml(label)}</span>
        </div>
        <p class="component-desc">${escapeHtml(comp.description || 'Standard platform operational service.')}</p>
      `;
      componentsGrid.appendChild(card);
    });
  }

  /**
   * Render Active and Past Advisories
   */
  function renderAdvisories(advisories) {
    if (!activeAdvisoriesContainer || !activeCountBadge) return;

    const activeList = advisories.filter(a => a.status !== 'RESOLVED' && a.status !== 'CLOSED' && !a.isCorrected);
    const pastList = advisories.filter(a => a.status === 'RESOLVED' || a.status === 'CLOSED');

    activeCountBadge.textContent = `${activeList.length} Active`;
    if (activeList.length > 0) {
      activeCountBadge.classList.add('badge-active');
      activeCountBadge.classList.remove('badge-outline');
    } else {
      activeCountBadge.classList.remove('badge-active');
      activeCountBadge.classList.add('badge-outline');
    }

    // Active
    if (activeList.length === 0) {
      activeAdvisoriesContainer.innerHTML = `
        <div class="empty-state-card" id="no-active-advisories">
          <svg class="check-circle" viewBox="0 0 24 24" width="28" height="28" fill="none" stroke="#10b981" stroke-width="2">
            <path d="M22 11.08V12a10 10 0 1 1-5.93-9.14"></path>
            <polyline points="22 4 12 14.01 9 11.01"></polyline>
          </svg>
          <p>No active incidents or service advisories. All platform services are running normally.</p>
        </div>
      `;
    } else {
      activeAdvisoriesContainer.innerHTML = activeList.map(a => renderAdvisoryCard(a, false)).join('');
    }

    // Past
    if (pastAdvisoriesContainer) {
      if (pastList.length === 0) {
        pastAdvisoriesContainer.innerHTML = `
          <div class="empty-state-card" id="no-past-advisories">
            <p class="text-muted">No historical service interruptions recorded in the current retention window.</p>
          </div>
        `;
      } else {
        pastAdvisoriesContainer.innerHTML = pastList.map(a => renderAdvisoryCard(a, true)).join('');
      }
    }
  }

  /**
   * Render single advisory card with recovery updates timeline
   */
  function renderAdvisoryCard(advisory, isPast) {
    const cardClass = isPast ? 'advisory-card resolved' : 'advisory-card';
    const timelineItems = (advisory.recoveryUpdates || []).map((ru, index) => {
      const isLatest = index === 0;
      return `
        <div class="timeline-entry ${isLatest ? 'latest' : ''}">
          <div class="timeline-meta">${formatDate(ru.publishedAt || ru.createdAt)} &bull; ${escapeHtml(ru.recoveryStage || 'UPDATE')}</div>
          <div class="timeline-body">${escapeHtml(ru.updateBody || '')}</div>
        </div>
      `;
    }).join('');

    const timelineHtml = timelineItems.length > 0
      ? `<div class="advisory-timeline">${timelineItems}</div>`
      : '';

    return `
      <div class="advisory-card ${cardClass}" id="advisory-${escapeHtml(advisory.referenceNumber)}">
        <div class="advisory-card-header">
          <div class="advisory-title-group">
            <h3>${escapeHtml(advisory.headline || 'Service Advisory')}</h3>
            <div class="advisory-meta">
              <code>${escapeHtml(advisory.referenceNumber)}</code>
              <span>&bull;</span>
              <span>Published: ${formatDate(advisory.publishedAt)}</span>
              ${advisory.affectedComponentName ? `<span>&bull; Affected: ${escapeHtml(advisory.affectedComponentName)}</span>` : ''}
            </div>
          </div>
          <span class="badge ${isPast ? 'badge-outline' : 'badge-active'}">${escapeHtml(advisory.communicationType || 'ADVISORY')}</span>
        </div>
        <div class="advisory-content">
          <p>${escapeHtml(advisory.messageBody || '')}</p>
        </div>
        ${timelineHtml}
      </div>
    `;
  }

  /**
   * Refresh all status page data
   */
  async function refreshData() {
    if (lastUpdatedEl) {
      lastUpdatedEl.textContent = 'Updating...';
    }
    const icon = refreshBtn ? refreshBtn.querySelector('.icon') : null;
    if (icon) icon.classList.add('spin');

    try {
      const [overview, advisories] = await Promise.all([
        fetchOverview(),
        fetchAdvisories()
      ]);

      renderOverallBanner(overview);

      if (overview && overview.components) {
        renderComponentsGrid(overview.components);
      }

      renderAdvisories(advisories || []);

      if (lastUpdatedEl) {
        const now = new Date();
        lastUpdatedEl.textContent = `Last updated at ${now.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit', second: '2-digit' })}`;
      }
    } catch (err) {
      console.error('Error refreshing status page:', err);
      if (lastUpdatedEl) {
        lastUpdatedEl.textContent = 'Update failed';
      }
    } finally {
      if (icon) icon.classList.remove('spin');
    }
  }

  // Initialization
  function init() {
    if (refreshBtn) {
      refreshBtn.addEventListener('click', () => refreshData());
    }

    refreshData();

    // Refresh every 60 seconds
    if (refreshTimer) clearInterval(refreshTimer);
    refreshTimer = setInterval(refreshData, 60000);
  }

  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', init);
  } else {
    init();
  }
})();

