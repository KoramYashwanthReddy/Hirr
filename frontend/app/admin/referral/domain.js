/**
 * Referral Domain Model & Business Rules Definition (Module 02)
 * Dashboard UI Controller
 */

import { referralDomainApi } from './domain.api.js';

export function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

document.addEventListener('DOMContentLoaded', () => {
    initDomainDashboard();
});

let cachedRules = [];
let cachedConcepts = [];
let cachedPolicies = [];

async function initDomainDashboard() {
    setupTabs();
    setupModals();
    setupFilters();
    setupValidatorForm();

    await loadAllDomainData();
}

async function loadAllDomainData() {
    try {
        await Promise.all([
            loadOverview(),
            loadConcepts(),
            loadRules(),
            loadPolicies()
        ]);
    } catch (err) {
        console.error('Error loading referral domain data:', err);
    }
}

async function loadOverview() {
    try {
        const overview = await referralDomainApi.getDomainOverview();
        if (!overview) return;

        document.getElementById('metric-concepts').textContent = overview.totalConcepts || 8;
        document.getElementById('metric-rules').textContent = overview.totalBusinessRules || 24;
        document.getElementById('metric-enforced').textContent = overview.activeEnforcedRules || 18;
        document.getElementById('metric-planned').textContent = overview.plannedRules || 6;
        document.getElementById('tab-badge-rules').textContent = overview.totalBusinessRules || 24;

        if (overview.timestamp) {
            document.getElementById('ref-last-checked').textContent = new Date(overview.timestamp).toLocaleTimeString();
        }
    } catch (err) {
        console.error('Error loading overview:', err);
    }
}

async function loadConcepts() {
    try {
        cachedConcepts = await referralDomainApi.getDomainConcepts();
        renderConcepts(cachedConcepts);
    } catch (err) {
        console.error('Error loading concepts:', err);
        document.getElementById('concepts-container').innerHTML = `
            <div style="color: #dc2626;">Failed to load concepts: ${escapeHtml(err.message)}</div>
        `;
    }
}

function renderConcepts(concepts) {
    const container = document.getElementById('concepts-container');
    if (!concepts.length) {
        container.innerHTML = `<div style="color: #64748b;">No domain concepts defined.</div>`;
        return;
    }

    container.innerHTML = concepts.map(c => `
        <div class="ref-concept-card">
            <div style="display:flex; justify-content:space-between; align-items:center;">
                <span class="ref-badge" style="background:#ede9fe;color:#5b21b6;">${escapeHtml(c.conceptId)}</span>
                <span style="font-size:11px; color:#64748b; font-weight:600;">${escapeHtml(c.responsibleModule)}</span>
            </div>
            <div class="ref-concept-title">${escapeHtml(c.name)}</div>
            <div class="ref-concept-desc">${escapeHtml(c.description)}</div>
            <div class="ref-concept-meta">
                <div><strong>Domain Ownership:</strong> ${escapeHtml(c.ownership)}</div>
                <div><strong>Referenced Entities:</strong> ${c.referencedEntities ? c.referencedEntities.map(e => `<code style="background:#e2e8f0;padding:2px 5px;border-radius:4px;margin-right:4px;">${escapeHtml(e)}</code>`).join('') : 'None'}</div>
                <div style="margin-top:4px; color:#4338ca;"><strong>Key Invariants:</strong> ${c.keyInvariants ? c.keyInvariants.join(' • ') : 'None'}</div>
                <div style="margin-top:2px; font-size:11px; color:#d97706;"><strong>Deferred Scope:</strong> ${escapeHtml(c.deferredScope)}</div>
            </div>
        </div>
    `).join('');
}

async function loadRules() {
    try {
        const catFilter = document.getElementById('rules-category-filter').value;
        const layerFilter = document.getElementById('rules-layer-filter').value;
        cachedRules = await referralDomainApi.getBusinessRules(catFilter, layerFilter);
        renderRulesTable(cachedRules);
    } catch (err) {
        console.error('Error loading rules:', err);
        document.getElementById('rules-tbody').innerHTML = `
            <tr><td colspan="8" style="color: #dc2626; text-align: center; padding: 20px;">Failed to load rules: ${escapeHtml(err.message)}</td></tr>
        `;
    }
}

function renderRulesTable(rules) {
    const tbody = document.getElementById('rules-tbody');
    document.getElementById('rules-count').textContent = rules.length;

    if (!rules.length) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align: center; color: #64748b; padding: 24px;">No rules match the selected filter.</td></tr>`;
        return;
    }

    tbody.innerHTML = rules.map(r => `
        <tr>
            <td style="font-weight: 700; color: #334155;">${escapeHtml(r.ruleId)}</td>
            <td style="font-weight: 600;">
                <div>${escapeHtml(r.ruleName)}</div>
                <div style="font-size: 11px; color: #64748b; margin-top: 2px;">${escapeHtml(r.description)}</div>
            </td>
            <td><span class="ref-badge" style="background:#f1f5f9;color:#334155;">${escapeHtml(r.category)}</span></td>
            <td><span class="ref-chip ${getLayerChipClass(r.enforcementLayer)}">${escapeHtml(r.enforcementLayer)}</span></td>
            <td><code style="font-size: 11px; background: #fee2e2; color: #991b1b; padding: 2px 6px; border-radius: 4px;">${escapeHtml(r.errorCode)}</code></td>
            <td style="font-size: 12px; color: #334155;">${escapeHtml(r.responsibleModule)}</td>
            <td><span class="ref-chip ${getStatusChipClass(r.status)}">${escapeHtml(r.status)}</span></td>
            <td>
                <button class="ref-action-link" style="background:none;border:none;" data-view-rule="${escapeHtml(r.ruleId)}">Details</button>
            </td>
        </tr>
    `).join('');

    tbody.querySelectorAll('[data-view-rule]').forEach(btn => {
        btn.addEventListener('click', () => {
            const id = btn.getAttribute('data-view-rule');
            showRuleDetail(id);
        });
    });
}

function getLayerChipClass(layer) {
    switch (layer) {
        case 'ENTITY_INVARIANT': return 'chip-invariant';
        case 'APPLICATION_SERVICE': return 'chip-service';
        case 'DATABASE_CONSTRAINT': return 'chip-constraint';
        case 'GATEWAY_SECURITY': return 'chip-gateway';
        default: return 'chip-service';
    }
}

function getStatusChipClass(status) {
    switch (status) {
        case 'ACTIVE_ENFORCED': return 'chip-active';
        case 'PLANNED_FUTURE_MODULE': return 'chip-planned';
        case 'CONFIGURABLE_TENANT': return 'chip-configurable';
        default: return 'chip-planned';
    }
}

function showRuleDetail(ruleId) {
    const rule = cachedRules.find(r => r.ruleId === ruleId);
    if (!rule) return;

    const modal = document.getElementById('modal-rule-detail');
    const body = document.getElementById('modal-rule-body');

    body.innerHTML = `
        <div style="display:flex; justify-content:space-between; align-items:center;">
            <h4 style="margin:0; font-size:16px;">${escapeHtml(rule.ruleId)}: ${escapeHtml(rule.ruleName)}</h4>
            <span class="ref-chip ${getStatusChipClass(rule.status)}">${escapeHtml(rule.status)}</span>
        </div>
        <div><strong>Category:</strong> ${escapeHtml(rule.category)}</div>
        <div><strong>Description:</strong> <div style="background:#f8fafc;padding:8px;border-radius:6px;border:1px solid #e2e8f0;margin-top:4px;">${escapeHtml(rule.description)}</div></div>
        <div><strong>Business Purpose:</strong> <div style="color:#475569;">${escapeHtml(rule.businessPurpose)}</div></div>
        <div style="display:grid; grid-template-columns: 1fr 1fr; gap:10px; background:#f8fafc; padding:10px; border-radius:6px; border:1px solid #e2e8f0;">
            <div><strong>Enforcement Layer:</strong> <span class="ref-chip ${getLayerChipClass(rule.enforcementLayer)}">${escapeHtml(rule.enforcementLayer)}</span></div>
            <div><strong>Error Code:</strong> <code style="color:#991b1b;">${escapeHtml(rule.errorCode)}</code></div>
            <div><strong>Responsible Module:</strong> ${escapeHtml(rule.responsibleModule)}</div>
            <div><strong>Validation Outcome:</strong> ${escapeHtml(rule.validationOutcome)}</div>
        </div>
        <div><strong>Dependencies:</strong> ${rule.dependencies ? rule.dependencies.map(d => `<span style="background:#e0e7ff;color:#3730a3;padding:2px 6px;border-radius:4px;font-size:11px;margin-right:4px;">${escapeHtml(d)}</span>`).join('') : 'None'}</div>
        <div><strong>Automated Test Coverage:</strong> <code>${escapeHtml(rule.testCoverage)}</code></div>
    `;

    modal.classList.add('active');
}

async function loadPolicies() {
    try {
        cachedPolicies = await referralDomainApi.getPolicyBoundaries();
        renderPolicies(cachedPolicies);
    } catch (err) {
        console.error('Error loading policy boundaries:', err);
    }
}

function renderPolicies(policies) {
    const container = document.getElementById('policies-container');
    if (!policies.length) {
        container.innerHTML = `<div style="color: #64748b;">No policy boundaries defined.</div>`;
        return;
    }

    container.innerHTML = policies.map(p => `
        <div class="ref-card-box">
            <div style="display:flex; justify-content:space-between; align-items:center;">
                <h4 style="margin:0; font-size:15px; color:#0f172a;">${escapeHtml(p.boundaryId)}: ${escapeHtml(p.name)}</h4>
                <span class="ref-badge" style="background:#f1f5f9;color:#334155;">Policy Boundary</span>
            </div>
            <p style="font-size:13px; color:#475569; margin:8px 0;">${escapeHtml(p.description)}</p>
            <div style="display:grid; grid-template-columns: 1fr 1fr; gap:12px; font-size:12px; margin-top:10px;">
                <div style="background:#eff6ff; padding:10px; border-radius:6px; border:1px solid #bfdbfe;">
                    <strong style="color:#1e40af;">Platform Authority:</strong>
                    <div style="color:#1e3a8a; margin-top:4px;">${escapeHtml(p.platformAuthority)}</div>
                </div>
                <div style="background:#f0fdf4; padding:10px; border-radius:6px; border:1px solid #bbf7d0;">
                    <strong style="color:#166534;">Company Configurability:</strong>
                    <div style="color:#14532d; margin-top:4px;">${escapeHtml(p.companyConfigurability)}</div>
                </div>
            </div>
            <div style="margin-top:10px; font-size:12px;">
                <strong>Immutable Invariants:</strong> ${p.immutableInvariants ? p.immutableInvariants.map(i => `<span style="background:#f1f5f9;padding:2px 6px;border-radius:4px;margin-right:4px;">${escapeHtml(i)}</span>`).join('') : 'None'}
            </div>
            <div style="margin-top:6px; font-size:12px; color:#92400e;">
                <strong>Financial Decoupling Policy:</strong> ${escapeHtml(p.financialDecouplingPolicy)}
            </div>
        </div>
    `).join('');
}

function setupValidatorForm() {
    const form = document.getElementById('form-validator');
    form.addEventListener('submit', async (e) => {
        e.preventDefault();

        const payload = {
            referrerUserId: Number(document.getElementById('v-referrer-id').value),
            candidateUserId: document.getElementById('v-candidate-id').value ? Number(document.getElementById('v-candidate-id').value) : null,
            companyId: Number(document.getElementById('v-company-id').value),
            tenantContextCompanyId: document.getElementById('v-tenant-id').value ? Number(document.getElementById('v-tenant-id').value) : null,
            jobId: Number(document.getElementById('v-job-id').value),
            isJobActive: document.getElementById('v-job-active').value === 'true',
            isCampaignActive: true,
            bountyAmount: Number(document.getElementById('v-bounty').value),
            currency: document.getElementById('v-currency').value.trim(),
            isExistingActiveCandidate: document.getElementById('v-collision').value === 'true',
            isHired: document.getElementById('v-hired').value === 'true',
            isRetentionPeriodMet: document.getElementById('v-retention').value === 'true',
            hasEarlyResigned: document.getElementById('v-resigned').value === 'true'
        };

        const placeholder = document.getElementById('validator-result-placeholder');
        const card = document.getElementById('validator-result-card');

        try {
            placeholder.style.display = 'none';
            card.style.display = 'flex';
            card.className = 'ref-val-result';
            card.innerHTML = '<div>Evaluating domain invariants...</div>';

            const res = await referralDomainApi.validatePayload(payload);

            card.className = `ref-val-result ${res.valid ? 'valid' : 'invalid'}`;
            card.innerHTML = `
                <div style="display:flex; justify-content:space-between; align-items:center;">
                    <strong style="font-size:15px;">${res.valid ? '✓ VALID REFERRAL PAYLOAD' : '✗ DOMAIN INVARIANT VIOLATIONS DETECTED'}</strong>
                    <span style="font-size:11px;">Evaluated ${res.evaluatedRulesCount} Rules</span>
                </div>
                <div style="display:flex; gap:8px; margin: 4px 0;">
                    <div><strong>Pipeline Admission:</strong> <span class="ref-chip ${res.referralEligibility === 'ELIGIBLE' ? 'chip-active' : 'chip-constraint'}">${escapeHtml(res.referralEligibility)}</span></div>
                    <div><strong>Reward Status:</strong> <span class="ref-chip chip-service">${escapeHtml(res.rewardEligibility)}</span></div>
                </div>
                <div>${escapeHtml(res.financialSettlementAdvice)}</div>
                ${res.ruleViolations && res.ruleViolations.length ? `
                    <div style="border-top:1px solid #fca5a5; padding-top:8px; margin-top:4px;">
                        <strong>Rule Violations:</strong>
                        <ul style="margin:4px 0 0 16px; padding:0;">
                            ${res.ruleViolations.map(v => `<li>${escapeHtml(v)}</li>`).join('')}
                        </ul>
                    </div>
                ` : ''}
            `;
        } catch (err) {
            card.className = 'ref-val-result invalid';
            card.innerHTML = `<strong>Evaluation Error:</strong> ${escapeHtml(err.message)}`;
        }
    });
}

function setupTabs() {
    const tabBtns = document.querySelectorAll('.ref-tab-btn');
    tabBtns.forEach(btn => {
        btn.addEventListener('click', () => {
            tabBtns.forEach(b => {
                b.classList.remove('active');
                b.setAttribute('aria-selected', 'false');
            });
            document.querySelectorAll('.ref-tab-pane').forEach(p => p.classList.remove('active'));

            btn.classList.add('active');
            btn.setAttribute('aria-selected', 'true');

            const tabName = btn.getAttribute('data-tab');
            const targetPane = document.getElementById(`pane-${tabName}`);
            if (targetPane) {
                targetPane.classList.add('active');
            }
        });
    });
}

function setupModals() {
    document.querySelectorAll('[data-close-modal]').forEach(btn => {
        btn.addEventListener('click', () => {
            document.querySelectorAll('.ref-modal-backdrop').forEach(m => m.classList.remove('active'));
        });
    });

    document.querySelectorAll('.ref-modal-backdrop').forEach(backdrop => {
        backdrop.addEventListener('click', (e) => {
            if (e.target === backdrop) {
                backdrop.classList.remove('active');
            }
        });
    });

    document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape') {
            document.querySelectorAll('.ref-modal-backdrop').forEach(m => m.classList.remove('active'));
        }
    });
}

function setupFilters() {
    const search = document.getElementById('rules-search');
    const cat = document.getElementById('rules-category-filter');
    const layer = document.getElementById('rules-layer-filter');

    const filterRules = () => {
        const query = search.value.trim().toLowerCase();
        const selectedCat = cat.value;
        const selectedLayer = layer.value;

        const filtered = cachedRules.filter(r => {
            const matchesQuery = !query ||
                r.ruleId.toLowerCase().includes(query) ||
                r.ruleName.toLowerCase().includes(query) ||
                r.description.toLowerCase().includes(query) ||
                r.errorCode.toLowerCase().includes(query);
            const matchesCat = selectedCat === 'ALL' || r.category === selectedCat;
            const matchesLayer = selectedLayer === 'ALL' || r.enforcementLayer === selectedLayer;
            return matchesQuery && matchesCat && matchesLayer;
        });

        renderRulesTable(filtered);
    };

    search.addEventListener('input', filterRules);
    cat.addEventListener('change', filterRules);
    layer.addEventListener('change', filterRules);
}

