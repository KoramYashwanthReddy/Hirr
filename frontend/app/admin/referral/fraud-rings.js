/**
 * Module 25: Coordinated Fraud Ring Detection & Abuse Analysis Controller
 */

import { fraudRingsApi } from './fraud-rings.api.js';

let activeCompanyId = null;
let selectedClusterId = null;

document.addEventListener('DOMContentLoaded', () => {
  initSubsystem();
});

function initSubsystem() {
  const urlParams = new URLSearchParams(window.location.search);
  activeCompanyId = urlParams.get('companyId') ? parseInt(urlParams.get('companyId'), 10) : null;

  bindEventListeners();
  loadMetrics();
  loadClusters();
}

function bindEventListeners() {
  document.getElementById('analysisForm')?.addEventListener('submit', handleTriggerAnalysis);
  document.getElementById('btnApplyFilters')?.addEventListener('click', () => loadClusters());
  document.getElementById('btnRefreshClusters')?.addEventListener('click', () => {
    loadMetrics();
    loadClusters();
  });

  document.getElementById('btnCloseModal')?.addEventListener('click', closeClusterModal);
  document.getElementById('clusterModal')?.addEventListener('click', (e) => {
    if (e.target.id === 'clusterModal') closeClusterModal();
  });

  document.getElementById('btnStatusInvestigating')?.addEventListener('click', () => updateStatus('UNDER_INVESTIGATION'));
  document.getElementById('btnStatusDismiss')?.addEventListener('click', () => updateStatus('DISMISSED'));
  document.getElementById('btnStatusViolation')?.addEventListener('click', () => updateStatus('CONFIRMED_VIOLATION'));
}

async function loadMetrics() {
  try {
    const metrics = await fraudRingsApi.getMetrics(activeCompanyId);
    if (!metrics) return;

    document.getElementById('kpiTotalClusters').textContent = metrics.totalClusters ?? 0;
    document.getElementById('kpiHighCritical').textContent = (metrics.highSeverityClusters || 0) + (metrics.criticalSeverityClusters || 0);
    document.getElementById('kpiUnderInvestigation').textContent = metrics.underInvestigationCount ?? 0;
    document.getElementById('kpiTotalRuns').textContent = metrics.totalAnalysisRuns ?? 0;
  } catch (err) {
    console.warn('Could not load fraud ring metrics:', err);
  }
}

async function loadClusters() {
  const tbody = document.getElementById('clustersTableBody');
  tbody.innerHTML = '<tr><td colspan="10" style="text-align: center; color: var(--fr-text-muted);">Loading clusters...</td></tr>';

  const severity = document.getElementById('filterSeverity')?.value || null;
  const status = document.getElementById('filterStatus')?.value || null;
  const pattern = document.getElementById('filterPattern')?.value || null;

  try {
    const pageData = await fraudRingsApi.getClusters(activeCompanyId, { severity, status, pattern, page: 0, size: 50 });
    const clusters = pageData?.content || [];

    if (clusters.length === 0) {
      tbody.innerHTML = '<tr><td colspan="10" style="text-align: center; color: var(--fr-text-muted); padding: 30px;">No suspicious clusters identified. Graph connectivity satisfies baseline criteria.</td></tr>';
      return;
    }

    tbody.innerHTML = clusters.map(c => `
      <tr>
        <td><strong>${escapeHtml(c.clusterReference)}</strong></td>
        <td>${escapeHtml(c.clusterName)}</td>
        <td><span class="badge badge-secondary">${escapeHtml(c.primaryPattern)}</span></td>
        <td><span class="badge-sev ${c.severity}">${c.severity}</span></td>
        <td><strong>${c.riskScore}</strong>/100</td>
        <td>${Math.round((c.confidenceScore || 0) * 100)}%</td>
        <td><span class="badge-status ${c.status}">${c.status}</span></td>
        <td>${c.memberCount} nodes</td>
        <td>${formatDate(c.detectedAt)}</td>
        <td>
          <button class="btn btn-secondary btn-sm btn-inspect" data-id="${c.id}">Inspect</button>
        </td>
      </tr>
    `).join('');

    tbody.querySelectorAll('.btn-inspect').forEach(btn => {
      btn.addEventListener('click', () => openClusterModal(btn.dataset.id));
    });

  } catch (err) {
    tbody.innerHTML = `<tr><td colspan="10" style="text-align: center; color: var(--fr-danger);">Error loading clusters: ${escapeHtml(err.message)}</td></tr>`;
  }
}

async function handleTriggerAnalysis(e) {
  e.preventDefault();
  const statusDiv = document.getElementById('analysisRunStatus');
  const btn = document.getElementById('btnTriggerAnalysis');
  btn.disabled = true;
  btn.textContent = 'Analyzing Graph...';

  statusDiv.style.display = 'block';
  statusDiv.style.color = 'var(--fr-info)';
  statusDiv.textContent = 'Building bounded relationship graph and executing pattern detectors...';

  const lookbackDays = parseInt(document.getElementById('anaLookbackDays').value, 10) || 30;
  const maxTraversalDepth = parseInt(document.getElementById('anaMaxDepth').value, 10) || 3;
  const campaignVal = document.getElementById('anaCampaignId').value;
  const campaignId = campaignVal ? parseInt(campaignVal, 10) : null;

  try {
    const run = await fraudRingsApi.triggerAnalysis(activeCompanyId, {
      lookbackDays,
      maxTraversalDepth,
      campaignId
    });

    statusDiv.style.color = 'var(--fr-success)';
    statusDiv.textContent = `Analysis completed! Evaluated ${run.nodesEvaluated} nodes, ${run.edgesEvaluated} edges in ${run.durationMs}ms. Detected ${run.clustersFound} suspicious cluster(s).`;

    loadMetrics();
    loadClusters();
  } catch (err) {
    statusDiv.style.color = 'var(--fr-danger)';
    statusDiv.textContent = `Analysis failed: ${err.message}`;
  } finally {
    btn.disabled = false;
    btn.textContent = 'Trigger Analysis Run';
  }
}

async function openClusterModal(clusterId) {
  selectedClusterId = clusterId;
  const modal = document.getElementById('clusterModal');
  modal.style.display = 'flex';

  try {
    const detail = await fraudRingsApi.getClusterDetail(activeCompanyId, clusterId);
    document.getElementById('modalClusterTitle').textContent = `${detail.clusterName} (${detail.clusterReference})`;

    // Render Reasons
    let reasons = [];
    try {
      reasons = typeof detail.detectionReasonsJson === 'string'
        ? JSON.parse(detail.detectionReasonsJson)
        : (detail.detectionReasonsJson || []);
    } catch (e) {
      reasons = [detail.detectionReasonsJson];
    }
    const ulReasons = document.getElementById('modalDetectionReasons');
    ulReasons.innerHTML = reasons.map(r => `<li>${escapeHtml(r)}</li>`).join('');

    // Render Members
    const tbodyMembers = document.getElementById('modalMembersTableBody');
    tbodyMembers.innerHTML = (detail.members || []).map(m => `
      <tr>
        <td><span class="badge badge-secondary">${escapeHtml(m.entityType)}</span></td>
        <td><code>${escapeHtml(m.entityId)}</code></td>
        <td>${escapeHtml(m.displayLabel || '-')}</td>
        <td><span class="badge-status ${m.roleInCluster === 'RING_LEADER' ? 'CONFIRMED_VIOLATION' : 'DETECTED'}">${escapeHtml(m.roleInCluster)}</span></td>
      </tr>
    `).join('');

    // Render Visual Graph Canvas
    renderGraphCanvas(detail.graphNodes || [], detail.graphEdges || []);

  } catch (err) {
    alert('Failed to load cluster details: ' + err.message);
    closeClusterModal();
  }
}

function closeClusterModal() {
  document.getElementById('clusterModal').style.display = 'none';
  selectedClusterId = null;
}

async function updateStatus(newStatus) {
  if (!selectedClusterId) return;
  try {
    await fraudRingsApi.updateClusterStatus(activeCompanyId, selectedClusterId, {
      status: newStatus,
      reviewNotes: 'Reviewed via Coordinated Fraud Ring Console'
    });
    closeClusterModal();
    loadMetrics();
    loadClusters();
  } catch (err) {
    alert('Failed to update status: ' + err.message);
  }
}

/**
 * Renders graph nodes and directed edges on HTML5 Canvas.
 */
function renderGraphCanvas(nodes, edges) {
  const canvas = document.getElementById('graphCanvas');
  if (!canvas) return;

  const ctx = canvas.getContext('2d');
  const width = canvas.parentElement.clientWidth || 800;
  const height = canvas.parentElement.clientHeight || 400;

  canvas.width = width;
  canvas.height = height;

  ctx.clearRect(0, 0, width, height);

  if (nodes.length === 0) {
    ctx.fillStyle = '#64748b';
    ctx.font = '14px sans-serif';
    ctx.textAlign = 'center';
    ctx.fillText('No graph nodes to display', width / 2, height / 2);
    return;
  }

  // Radial node positioning
  const centerX = width / 2;
  const centerY = height / 2;
  const radius = Math.min(width, height) * 0.38;

  const nodePositions = {};
  const total = nodes.length;

  nodes.forEach((n, idx) => {
    const angle = (2 * Math.PI * idx) / total - Math.PI / 2;
    nodePositions[n.id] = {
      x: centerX + radius * Math.cos(angle),
      y: centerY + radius * Math.sin(angle),
      node: n
    };
  });

  // Draw Edges with arrowheads
  ctx.strokeStyle = '#475569';
  ctx.lineWidth = 1.5;

  edges.forEach(e => {
    const p1 = nodePositions[e.sourceId];
    const p2 = nodePositions[e.targetId];
    if (p1 && p2) {
      drawArrow(ctx, p1.x, p1.y, p2.x, p2.y);
    }
  });

  // Draw Nodes
  nodes.forEach(n => {
    const pos = nodePositions[n.id];
    if (!pos) return;

    ctx.beginPath();
    ctx.arc(pos.x, pos.y, 16, 0, 2 * Math.PI);
    ctx.fillStyle = getNodeColor(n.entityType);
    ctx.fill();
    ctx.lineWidth = 2;
    ctx.strokeStyle = '#f8fafc';
    ctx.stroke();

    // Node text label
    ctx.fillStyle = '#e2e8f0';
    ctx.font = '10px sans-serif';
    ctx.textAlign = 'center';
    const label = n.displayLabel ? (n.displayLabel.length > 15 ? n.displayLabel.substring(0, 13) + '..' : n.displayLabel) : n.entityId;
    ctx.fillText(label, pos.x, pos.y + 26);
  });
}

function drawArrow(ctx, fromX, fromY, toX, toY) {
  const headlen = 8;
  const angle = Math.atan2(toY - fromY, toX - fromX);
  const offset = 18; // radius of node circle + padding

  const startX = fromX + offset * Math.cos(angle);
  const startY = fromY + offset * Math.sin(angle);
  const endX = toX - offset * Math.cos(angle);
  const endY = toY - offset * Math.sin(angle);

  ctx.beginPath();
  ctx.moveTo(startX, startY);
  ctx.lineTo(endX, endY);
  ctx.stroke();

  // Arrowhead
  ctx.beginPath();
  ctx.moveTo(endX, endY);
  ctx.lineTo(endX - headlen * Math.cos(angle - Math.PI / 6), endY - headlen * Math.sin(angle - Math.PI / 6));
  ctx.lineTo(endX - headlen * Math.cos(angle + Math.PI / 6), endY - headlen * Math.sin(angle + Math.PI / 6));
  ctx.fillStyle = '#94a3b8';
  ctx.fill();
}

function getNodeColor(type) {
  switch (type) {
    case 'ACCOUNT': return '#3b82f6';
    case 'CANDIDATE': return '#10b981';
    case 'REFERRAL': return '#f59e0b';
    case 'CAMPAIGN': return '#8b5cf6';
    case 'REWARD_CLAIM': return '#ec4899';
    default: return '#64748b';
  }
}

function formatDate(isoStr) {
  if (!isoStr) return '-';
  try {
    const d = new Date(isoStr);
    return d.toLocaleDateString() + ' ' + d.toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
  } catch (e) {
    return isoStr;
  }
}

function escapeHtml(str) {
  if (str == null) return '';
  return String(str)
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#039;');
}
