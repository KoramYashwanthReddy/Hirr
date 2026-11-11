/**
 * HirrApp Referral Configuration Management & Feature Flag Controller (Module 08)
 * Provides client-side input validation, deterministic precedence evaluation,
 * safe HTML escaping, confirmation modal handling for critical settings,
 * feature flag management, and Module 07 audit history integration.
 */

import { referralConfigApi } from './config.api.js';
import { getActiveCompanyId } from './referral-client.js';

export const CANONICAL_CONFIG_CATALOGUE = [
    // Category A: GENERAL_SETTINGS
    {
        configKey: 'referral.subsystem.enabled',
        displayName: 'Referral Subsystem Enabled',
        description: 'Master platform switch controlling whether the HirrApp Referral & Bounty Platform is active globally.',
        category: 'GENERAL_SETTINGS',
        valueType: 'BOOLEAN',
        defaultValue: 'true',
        supportedScope: 'PLATFORM',
        editable: true,
        featureFlag: false,
        mandatorySecurityRestriction: true,
        requiresConfirmation: true,
        minValue: null,
        maxValue: null,
        allowedValues: []
    },
    {
        configKey: 'referral.link_creation.enabled',
        displayName: 'Referral Link Generation Enabled',
        description: 'Controls whether eligible referrers may generate personal referral tracking links.',
        category: 'GENERAL_SETTINGS',
        valueType: 'BOOLEAN',
        defaultValue: 'true',
        supportedScope: 'BOTH',
        editable: true,
        featureFlag: false,
        mandatorySecurityRestriction: false,
        requiresConfirmation: true,
        minValue: null,
        maxValue: null,
        allowedValues: []
    },
    {
        configKey: 'referral.submission.enabled',
        displayName: 'Candidate Referral Submission Enabled',
        description: 'Controls whether new candidate referrals may be submitted into the recruitment pipeline.',
        category: 'GENERAL_SETTINGS',
        valueType: 'BOOLEAN',
        defaultValue: 'true',
        supportedScope: 'BOTH',
        editable: true,
        featureFlag: false,
        mandatorySecurityRestriction: false,
        requiresConfirmation: true,
        minValue: null,
        maxValue: null,
        allowedValues: []
    },
    {
        configKey: 'referral.campaign_discovery.enabled',
        displayName: 'Referral Campaign Discovery Enabled',
        description: 'Controls whether active referral campaigns are visible to eligible referrers in the discovery portal.',
        category: 'GENERAL_SETTINGS',
        valueType: 'BOOLEAN',
        defaultValue: 'true',
        supportedScope: 'BOTH',
        editable: true,
        featureFlag: false,
        mandatorySecurityRestriction: false,
        requiresConfirmation: false,
        minValue: null,
        maxValue: null,
        allowedValues: []
    },
    // Category B: REFERRAL_LIMITS
    {
        configKey: 'referral.limits.max_referrals_per_day',
        displayName: 'Max Referrals Per User Per Day',
        description: 'Maximum number of candidate referrals an individual referrer may submit within a 24-hour window.',
        category: 'REFERRAL_LIMITS',
        valueType: 'INTEGER',
        defaultValue: '25',
        supportedScope: 'BOTH',
        editable: true,
        featureFlag: false,
        mandatorySecurityRestriction: false,
        requiresConfirmation: false,
        minValue: 1,
        maxValue: 500,
        allowedValues: []
    },
    {
        configKey: 'referral.limits.max_active_campaigns',
        displayName: 'Max Active Campaigns Per Company',
        description: 'Maximum number of concurrent ACTIVE referral campaigns permitted for a single company tenant.',
        category: 'REFERRAL_LIMITS',
        valueType: 'INTEGER',
        defaultValue: '20',
        supportedScope: 'BOTH',
        editable: true,
        featureFlag: false,
        mandatorySecurityRestriction: false,
        requiresConfirmation: false,
        minValue: 1,
        maxValue: 200,
        allowedValues: []
    },
    {
        configKey: 'referral.limits.link_expiration_days',
        displayName: 'Default Referral Link Expiration (Days)',
        description: 'Default number of days before a newly generated referral tracking link expires.',
        category: 'REFERRAL_LIMITS',
        valueType: 'INTEGER',
        defaultValue: '30',
        supportedScope: 'BOTH',
        editable: true,
        featureFlag: false,
        mandatorySecurityRestriction: false,
        requiresConfirmation: false,
        minValue: 1,
        maxValue: 365,
        allowedValues: []
    },
    {
        configKey: 'referral.limits.min_campaign_duration_days',
        displayName: 'Minimum Campaign Duration (Days)',
        description: 'Minimum permitted duration in days for a referral campaign schedule.',
        category: 'REFERRAL_LIMITS',
        valueType: 'INTEGER',
        defaultValue: '7',
        supportedScope: 'BOTH',
        editable: true,
        featureFlag: false,
        mandatorySecurityRestriction: false,
        requiresConfirmation: false,
        minValue: 1,
        maxValue: 90,
        allowedValues: []
    },
    {
        configKey: 'referral.limits.max_campaign_duration_days',
        displayName: 'Maximum Campaign Duration (Days)',
        description: 'Maximum permitted duration in days for a referral campaign schedule.',
        category: 'REFERRAL_LIMITS',
        valueType: 'INTEGER',
        defaultValue: '180',
        supportedScope: 'BOTH',
        editable: true,
        featureFlag: false,
        mandatorySecurityRestriction: false,
        requiresConfirmation: false,
        minValue: 7,
        maxValue: 730,
        allowedValues: []
    },
    // Category C: ELIGIBILITY_CONTROLS
    {
        configKey: 'referral.eligibility.enforce_anti_self_referral',
        displayName: 'Enforce Anti-Self-Referral Invariant (REF-DOM-010)',
        description: 'Mandatory security and domain invariant prohibiting any user from referring themselves for an open role.',
        category: 'ELIGIBILITY_CONTROLS',
        valueType: 'BOOLEAN',
        defaultValue: 'true',
        supportedScope: 'PLATFORM',
        editable: false,
        featureFlag: false,
        mandatorySecurityRestriction: true,
        requiresConfirmation: true,
        minValue: null,
        maxValue: null,
        allowedValues: []
    },
    {
        configKey: 'referral.eligibility.require_candidate_consent',
        displayName: 'Require Candidate Consent Attestation',
        description: 'Requires the referrer to attest that the referred candidate has consented to being referred before submission.',
        category: 'ELIGIBILITY_CONTROLS',
        valueType: 'BOOLEAN',
        defaultValue: 'true',
        supportedScope: 'BOTH',
        editable: true,
        featureFlag: false,
        mandatorySecurityRestriction: false,
        requiresConfirmation: false,
        minValue: null,
        maxValue: null,
        allowedValues: []
    },
    {
        configKey: 'referral.eligibility.default_attribution_model',
        displayName: 'Default Referral Attribution Model',
        description: 'Determines how credit is assigned when multiple referrers share links with the same candidate.',
        category: 'ELIGIBILITY_CONTROLS',
        valueType: 'ENUM',
        defaultValue: 'FIRST_TOUCH',
        supportedScope: 'BOTH',
        editable: true,
        featureFlag: false,
        mandatorySecurityRestriction: false,
        requiresConfirmation: false,
        minValue: null,
        maxValue: null,
        allowedValues: ['FIRST_TOUCH', 'LAST_TOUCH', 'LINEAR_SPLIT']
    },
    // Category D: OPERATIONAL_CONTROLS
    {
        configKey: 'referral.operations.maintenance_mode',
        displayName: 'Referral Write Operations Maintenance Mode',
        description: 'When true, temporarily pauses referral write operations while keeping read-only views available.',
        category: 'OPERATIONAL_CONTROLS',
        valueType: 'BOOLEAN',
        defaultValue: 'false',
        supportedScope: 'PLATFORM',
        editable: true,
        featureFlag: false,
        mandatorySecurityRestriction: true,
        requiresConfirmation: true,
        minValue: null,
        maxValue: null,
        allowedValues: []
    },
    {
        configKey: 'referral.operations.safe_fallback_policy',
        displayName: 'Configuration Safe Fallback Policy',
        description: 'Defines fail-safe behavior when a configuration record is missing or unreadable.',
        category: 'OPERATIONAL_CONTROLS',
        valueType: 'ENUM',
        defaultValue: 'FAIL_CLOSED_SECURITY',
        supportedScope: 'PLATFORM',
        editable: false,
        featureFlag: false,
        mandatorySecurityRestriction: true,
        requiresConfirmation: true,
        minValue: null,
        maxValue: null,
        allowedValues: ['FAIL_CLOSED_SECURITY', 'CATALOGUE_DEFAULT']
    },
    // Category E: FEATURE_FLAGS
    {
        configKey: 'referral.feature.company_campaigns',
        displayName: 'Feature Flag: Company Referral Campaigns',
        description: 'Enables creation and management of tenant-scoped referral campaigns.',
        category: 'FEATURE_FLAGS',
        valueType: 'BOOLEAN',
        defaultValue: 'true',
        supportedScope: 'BOTH',
        editable: true,
        featureFlag: true,
        mandatorySecurityRestriction: false,
        requiresConfirmation: true,
        minValue: null,
        maxValue: null,
        allowedValues: []
    },
    {
        configKey: 'referral.feature.external_sourcer_referrals',
        displayName: 'Feature Flag: External Sourcer & Community Referrals',
        description: 'Enables controlled rollout of external sourcer referral submissions for authorized companies.',
        category: 'FEATURE_FLAGS',
        valueType: 'BOOLEAN',
        defaultValue: 'false',
        supportedScope: 'BOTH',
        editable: true,
        featureFlag: true,
        mandatorySecurityRestriction: false,
        requiresConfirmation: true,
        minValue: null,
        maxValue: null,
        allowedValues: []
    },
    {
        configKey: 'referral.feature.bounty_disbursement_settlement',
        displayName: 'Feature Flag: Financial Bounty Disbursement & Escrow Settlement',
        description: 'Controls financial bounty payout execution. Locked to false by mandatory platform restriction until Phase 6 escrow & payout modules are active.',
        category: 'FEATURE_FLAGS',
        valueType: 'BOOLEAN',
        defaultValue: 'false',
        supportedScope: 'PLATFORM',
        editable: false,
        featureFlag: true,
        mandatorySecurityRestriction: true,
        requiresConfirmation: true,
        minValue: null,
        maxValue: null,
        allowedValues: []
    }
];

/**
 * Escapes untrusted strings before rendering in HTML templates to prevent XSS injection.
 */
export function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

/**
 * Validates a configuration input value on the client before submitting to the server.
 */
export function validateConfigInputClient(definition, rawValue, scope = 'COMPANY', companyId = null) {
    if (!definition) {
        return { valid: false, error: 'Unrecognized configuration definition.' };
    }
    if (!definition.editable) {
        return { valid: false, error: `Setting '${definition.configKey}' is immutable and locked by platform security policy.` };
    }
    if (scope === 'COMPANY' && definition.supportedScope === 'PLATFORM') {
        return { valid: false, error: `Setting '${definition.configKey}' is PLATFORM-only and does not permit company overrides.` };
    }
    if (scope === 'COMPANY' && (!companyId || Number(companyId) <= 0)) {
        return { valid: false, error: 'A valid positive Company ID is required for COMPANY overrides.' };
    }
    if (rawValue === null || rawValue === undefined || String(rawValue).trim() === '') {
        return { valid: false, error: 'Configuration value is required.' };
    }

    const trimmed = String(rawValue).trim();

    if (definition.valueType === 'BOOLEAN') {
        if (trimmed.toLowerCase() !== 'true' && trimmed.toLowerCase() !== 'false') {
            return { valid: false, error: 'Value must be true or false.' };
        }
        return { valid: true, normalizedValue: trimmed.toLowerCase() };
    }

    if (definition.valueType === 'INTEGER') {
        if (!/^-?\d+$/.test(trimmed)) {
            return { valid: false, error: 'Value must be a whole integer.' };
        }
        const num = Number(trimmed);
        if (definition.minValue !== null && num < Number(definition.minValue)) {
            return { valid: false, error: `Value must be at least ${definition.minValue}.` };
        }
        if (definition.maxValue !== null && num > Number(definition.maxValue)) {
            return { valid: false, error: `Value must be at most ${definition.maxValue}.` };
        }
        return { valid: true, normalizedValue: String(num) };
    }

    if (definition.valueType === 'ENUM') {
        const upper = trimmed.toUpperCase();
        if (Array.isArray(definition.allowedValues) && definition.allowedValues.length > 0 && !definition.allowedValues.includes(upper)) {
            return { valid: false, error: `Allowed values: ${definition.allowedValues.join(', ')}` };
        }
        return { valid: true, normalizedValue: upper };
    }

    return { valid: true, normalizedValue: trimmed };
}

/**
 * Evaluates deterministic configuration & feature flag precedence locally:
 * 1. Mandatory Platform Security Lock
 * 2. Global Platform Disable (cannot be bypassed by company override)
 * 3. Authorized Company Override
 * 4. Persisted Platform Value
 * 5. Catalogue Default
 */
export function evaluateLocalPrecedence(definition, platformValue = null, companyOverrideValue = null, subsystemEnabled = true) {
    if (!definition.editable && definition.mandatorySecurityRestriction) {
        return {
            effectiveValue: definition.defaultValue,
            effectiveScope: 'MANDATORY_PLATFORM_RESTRICTION',
            inherited: true,
            reason: 'Locked by mandatory platform security invariant'
        };
    }

    if (!subsystemEnabled && definition.configKey !== 'referral.subsystem.enabled' && definition.valueType === 'BOOLEAN') {
        return {
            effectiveValue: 'false',
            effectiveScope: 'MANDATORY_PLATFORM_RESTRICTION',
            inherited: true,
            reason: 'Blocked because master referral.subsystem.enabled is false'
        };
    }

    const effectivePlatform = platformValue !== null && platformValue !== undefined ? String(platformValue) : definition.defaultValue;

    if (definition.valueType === 'BOOLEAN' && effectivePlatform === 'false' && companyOverrideValue === 'true') {
        return {
            effectiveValue: 'false',
            effectiveScope: 'PLATFORM_RESTRICTION_OVERRIDE',
            inherited: true,
            reason: 'Disabled globally at PLATFORM scope; company override cannot bypass global disable'
        };
    }

    if (companyOverrideValue !== null && companyOverrideValue !== undefined && definition.supportedScope !== 'PLATFORM') {
        return {
            effectiveValue: String(companyOverrideValue),
            effectiveScope: 'COMPANY',
            inherited: false,
            reason: 'Active COMPANY override'
        };
    }

    if (platformValue !== null && platformValue !== undefined) {
        return {
            effectiveValue: String(platformValue),
            effectiveScope: 'PLATFORM',
            inherited: true,
            reason: 'Inherited from persisted PLATFORM configuration'
        };
    }

    return {
        effectiveValue: definition.defaultValue,
        effectiveScope: 'DEFAULT',
        inherited: true,
        reason: 'Inherited from canonical catalogue default'
    };
}

let currentSettingsList = [];
let activeEditorSetting = null;
let pendingSavePayload = null;

function showAlert(message, type = 'info') {
    const banner = document.getElementById('ref-alert-banner');
    if (!banner) return;
    banner.className = `ref-alert ref-alert-${type}`;
    banner.textContent = message;
    banner.style.display = 'flex';
}

function buildFallbackEffectiveList(companyId = null, category = null) {
    return CANONICAL_CONFIG_CATALOGUE
        .filter(d => !category || d.category === category)
        .map(d => ({
            ...d,
            effectiveScope: !d.editable && d.mandatorySecurityRestriction ? 'MANDATORY_PLATFORM_RESTRICTION' : 'DEFAULT',
            companyId,
            effectiveValue: d.defaultValue,
            platformValue: d.defaultValue,
            companyOverrideValue: null,
            overriddenAtCompany: false,
            overriddenAtPlatform: false,
            inherited: true,
            version: 1,
            resolutionReason: !d.editable && d.mandatorySecurityRestriction
                ? 'Locked by mandatory platform security invariant'
                : 'Inherited from canonical catalogue default',
            updatedByDisplay: 'SYSTEM_CATALOGUE',
            updatedAt: null
        }));
}

async function loadOverview() {
    const companyInput = document.getElementById('filter-company-id');
    const companyId = companyInput && companyInput.value ? Number(companyInput.value) : getActiveCompanyId();
    try {
        const res = await referralConfigApi.getOverview(companyId);
        const data = res?.data;
        if (!data) return;

        const elDefs = document.getElementById('kpi-total-defs');
        if (elDefs) elDefs.textContent = String(data.totalDefinitions ?? 17);

        const elFlags = document.getElementById('kpi-total-flags');
        if (elFlags) elFlags.textContent = String(data.totalFeatureFlags ?? 3);

        const elOverrides = document.getElementById('kpi-active-overrides');
        if (elOverrides) {
            const totalOverrides = (data.persistedPlatformOverridesCount ?? 0) + (data.activeCompanyOverridesCount ?? 0);
            elOverrides.textContent = String(totalOverrides);
        }

        const elImmutable = document.getElementById('kpi-immutable-count');
        if (elImmutable) elImmutable.textContent = String(data.immutableSettingsCount ?? 3);
    } catch (err) {
        // Fallback KPIs remain rendered
    }
}

async function loadEffectiveConfigurations() {
    const tbody = document.getElementById('config-dashboard-tbody');
    if (!tbody) return;

    const companyIdVal = document.getElementById('filter-company-id')?.value;
    const categoryVal = document.getElementById('filter-category')?.value;
    const searchVal = (document.getElementById('filter-search')?.value || '').trim().toLowerCase();

    tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;">Loading effective referral configurations...</td></tr>`;

    try {
        const res = await referralConfigApi.getEffectiveConfigurations(
            companyIdVal ? Number(companyIdVal) : null,
            categoryVal || null
        );
        currentSettingsList = Array.isArray(res?.data) ? res.data : buildFallbackEffectiveList(companyIdVal ? Number(companyIdVal) : null, categoryVal);
    } catch (err) {
        currentSettingsList = buildFallbackEffectiveList(companyIdVal ? Number(companyIdVal) : null, categoryVal);
        showAlert(`Loaded canonical configuration catalogue (${err.message || 'offline fallback'})`, 'info');
    }

    const filtered = currentSettingsList.filter(item => {
        if (!searchVal) return true;
        return (item.configKey && item.configKey.toLowerCase().includes(searchVal))
            || (item.displayName && item.displayName.toLowerCase().includes(searchVal))
            || (item.description && item.description.toLowerCase().includes(searchVal));
    });

    renderDashboardTable(filtered);
}

function renderDashboardTable(items) {
    const tbody = document.getElementById('config-dashboard-tbody');
    if (!tbody) return;

    if (!items || items.length === 0) {
        tbody.innerHTML = `<tr><td colspan="9" style="text-align:center;color:#64748b;">No configuration settings match the active filter criteria.</td></tr>`;
        return;
    }

    tbody.innerHTML = items.map(item => {
        const boundsLabel = item.valueType === 'INTEGER' && item.minValue !== null
            ? `[${escapeHtml(item.minValue)}..${escapeHtml(item.maxValue)}]`
            : (Array.isArray(item.allowedValues) && item.allowedValues.length > 0
                ? escapeHtml(item.allowedValues.join(' | '))
                : '');

        let statusBadge = `<span class="ref-badge badge-inherited">INHERITED (${escapeHtml(item.effectiveScope)})</span>`;
        if (!item.editable) {
            statusBadge = `<span class="ref-badge badge-locked">IMMUTABLE LOCK</span>`;
        } else if (item.overriddenAtCompany) {
            statusBadge = `<span class="ref-badge badge-overridden">COMPANY OVERRIDE</span>`;
        } else if (item.overriddenAtPlatform) {
            statusBadge = `<span class="ref-badge badge-scope-platform">PLATFORM OVERRIDE</span>`;
        }

        const actionBtns = item.editable
            ? `<button class="ref-btn-secondary btn-open-editor" data-key="${escapeHtml(item.configKey)}" style="padding:4px 10px;font-size:12px;">Edit</button>
               ${item.overriddenAtCompany && item.companyId
                   ? `<button class="ref-btn-secondary btn-reset-override" data-key="${escapeHtml(item.configKey)}" data-company="${escapeHtml(item.companyId)}" style="padding:4px 8px;font-size:12px;color:#b91c1c;">Reset</button>`
                   : ''}`
            : `<span style="font-size:11px;color:#94a3b8;">Locked</span>`;

        return `
            <tr>
                <td>
                    <div style="font-weight:600;color:#0f172a;">${escapeHtml(item.displayName)}</div>
                    <code style="font-size:11px;color:#475569;">${escapeHtml(item.configKey)}</code>
                </td>
                <td><span class="ref-badge">${escapeHtml(item.category)}</span></td>
                <td>
                    <div><strong>${escapeHtml(item.valueType)}</strong></div>
                    <div style="font-size:11px;color:#64748b;">${boundsLabel}</div>
                </td>
                <td><code style="font-weight:700;color:#0f172a;">${escapeHtml(item.effectiveValue)}</code></td>
                <td><code>${escapeHtml(item.platformValue ?? item.defaultValue)}</code></td>
                <td><code>${escapeHtml(item.companyOverrideValue ?? '—')}</code></td>
                <td>
                    ${statusBadge}
                    <div style="font-size:11px;color:#64748b;margin-top:2px;">Scope: ${escapeHtml(item.supportedScope)}</div>
                </td>
                <td>v${escapeHtml(item.version ?? 1)}</td>
                <td><div style="display:flex;gap:6px;">${actionBtns}</div></td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-open-editor').forEach(btn => {
        btn.addEventListener('click', () => {
            const key = btn.getAttribute('data-key');
            const found = currentSettingsList.find(s => s.configKey === key);
            if (found) openEditorDrawer(found);
        });
    });

    tbody.querySelectorAll('.btn-reset-override').forEach(btn => {
        btn.addEventListener('click', async () => {
            const key = btn.getAttribute('data-key');
            const compId = Number(btn.getAttribute('data-company'));
            if (!key || !compId) return;
            try {
                await referralConfigApi.resetCompanyOverride(key, compId, 'Reset company override via admin console');
                showAlert(`Reset company override for '${key}'; now inherits platform default.`, 'success');
                await loadEffectiveConfigurations();
                await loadOverview();
            } catch (err) {
                showAlert(`Failed to reset override: ${err.message}`, 'error');
            }
        });
    });
}

function openEditorDrawer(setting) {
    activeEditorSetting = setting;
    document.getElementById('editor-config-key').textContent = setting.configKey;
    document.getElementById('editor-config-desc').textContent = setting.description || '';
    document.getElementById('editor-default-val').textContent = setting.defaultValue;
    document.getElementById('editor-effective-val').textContent = setting.effectiveValue;
    document.getElementById('editor-supported-scope').textContent = setting.supportedScope;
    document.getElementById('editor-version-val').textContent = `v${setting.version ?? 1}`;

    const scopeSelect = document.getElementById('editor-scope-select');
    if (setting.supportedScope === 'PLATFORM') {
        scopeSelect.value = 'PLATFORM';
        scopeSelect.disabled = true;
    } else {
        scopeSelect.disabled = false;
        scopeSelect.value = setting.companyId ? 'COMPANY' : 'PLATFORM';
    }

    const compInput = document.getElementById('editor-company-id');
    compInput.value = setting.companyId || document.getElementById('filter-company-id')?.value || '101';

    renderEditorValueControl(setting);

    const errBanner = document.getElementById('editor-validation-error');
    errBanner.style.display = 'none';

    document.getElementById('config-drawer-backdrop')?.classList.add('open');
    document.getElementById('config-editor-drawer')?.classList.add('open');
}

function renderEditorValueControl(setting) {
    const container = document.getElementById('editor-value-container');
    const hint = document.getElementById('editor-constraints-hint');
    if (!container) return;

    if (setting.valueType === 'BOOLEAN') {
        container.innerHTML = `
            <select id="editor-value-input" class="ref-select">
                <option value="true" ${setting.effectiveValue === 'true' ? 'selected' : ''}>true (Enabled)</option>
                <option value="false" ${setting.effectiveValue === 'false' ? 'selected' : ''}>false (Disabled)</option>
            </select>
        `;
        if (hint) hint.textContent = 'Boolean toggle (true or false).';
    } else if (setting.valueType === 'ENUM' && Array.isArray(setting.allowedValues) && setting.allowedValues.length > 0) {
        container.innerHTML = `
            <select id="editor-value-input" class="ref-select">
                ${setting.allowedValues.map(v => `<option value="${escapeHtml(v)}" ${setting.effectiveValue === v ? 'selected' : ''}>${escapeHtml(v)}</option>`).join('')}
            </select>
        `;
        if (hint) hint.textContent = `Allowed values: ${setting.allowedValues.join(', ')}`;
    } else if (setting.valueType === 'INTEGER') {
        container.innerHTML = `
            <input type="number" id="editor-value-input" class="ref-input"
                value="${escapeHtml(setting.effectiveValue)}"
                ${setting.minValue !== null ? `min="${escapeHtml(setting.minValue)}"` : ''}
                ${setting.maxValue !== null ? `max="${escapeHtml(setting.maxValue)}"` : ''}>
        `;
        if (hint) hint.textContent = `Integer range: ${setting.minValue ?? 'any'} to ${setting.maxValue ?? 'any'}`;
    } else {
        container.innerHTML = `
            <input type="text" id="editor-value-input" class="ref-input" value="${escapeHtml(setting.effectiveValue)}">
        `;
        if (hint) hint.textContent = 'Enter a valid configuration value.';
    }
}

function closeEditorDrawer() {
    document.getElementById('config-drawer-backdrop')?.classList.remove('open');
    document.getElementById('config-editor-drawer')?.classList.remove('open');
    activeEditorSetting = null;
}

async function handleSaveEditorClick() {
    if (!activeEditorSetting) return;
    const errBanner = document.getElementById('editor-validation-error');
    const scope = document.getElementById('editor-scope-select')?.value || 'PLATFORM';
    const companyIdRaw = document.getElementById('editor-company-id')?.value;
    const companyId = scope === 'COMPANY' && companyIdRaw ? Number(companyIdRaw) : null;
    const rawValue = document.getElementById('editor-value-input')?.value;
    const changeReason = document.getElementById('editor-change-reason')?.value || 'Updated via Referral Configuration Admin Console';

    const validation = validateConfigInputClient(activeEditorSetting, rawValue, scope, companyId);
    if (!validation.valid) {
        errBanner.textContent = validation.error;
        errBanner.style.display = 'block';
        return;
    }
    errBanner.style.display = 'none';

    const payload = {
        configKey: activeEditorSetting.configKey,
        scope,
        companyId,
        value: validation.normalizedValue,
        expectedVersion: activeEditorSetting.overriddenAtCompany || activeEditorSetting.overriddenAtPlatform
            ? activeEditorSetting.version
            : null,
        changeReason
    };

    if (activeEditorSetting.requiresConfirmation) {
        pendingSavePayload = payload;
        const modalMsg = document.getElementById('confirm-modal-message');
        if (modalMsg) {
            modalMsg.textContent = `You are about to change '${activeEditorSetting.displayName}' (${activeEditorSetting.configKey}) to '${payload.value}' at ${scope} scope. This change takes effect immediately upon save. Proceed?`;
        }
        document.getElementById('config-confirm-modal')?.classList.add('open');
    } else {
        await executeConfigurationSave(payload);
    }
}

async function executeConfigurationSave(payload) {
    try {
        await referralConfigApi.updateConfiguration(payload);
        showAlert(`Successfully updated '${payload.configKey}' to '${payload.value}' (${payload.scope}).`, 'success');
        closeEditorDrawer();
        document.getElementById('config-confirm-modal')?.classList.remove('open');
        pendingSavePayload = null;
        await loadEffectiveConfigurations();
        await loadFeatureFlags();
        await loadOverview();
    } catch (err) {
        const errBanner = document.getElementById('editor-validation-error');
        if (errBanner) {
            errBanner.textContent = err.message || 'Failed to update configuration.';
            errBanner.style.display = 'block';
        }
        document.getElementById('config-confirm-modal')?.classList.remove('open');
    }
}

async function loadFeatureFlags() {
    const tbody = document.getElementById('feature-flags-tbody');
    if (!tbody) return;

    const compVal = document.getElementById('flags-company-id')?.value || document.getElementById('filter-company-id')?.value;
    const companyId = compVal ? Number(compVal) : null;

    let flags = [];
    try {
        const res = await referralConfigApi.getFeatureFlags(companyId);
        flags = Array.isArray(res?.data) ? res.data : [];
    } catch (err) {
        flags = CANONICAL_CONFIG_CATALOGUE.filter(d => d.featureFlag).map(d => ({
            featureKey: d.configKey,
            displayName: d.displayName,
            description: d.description,
            companyId,
            enabled: d.defaultValue === 'true',
            globalEnabled: d.defaultValue === 'true',
            companyOverrideEnabled: null,
            defaultEnabled: d.defaultValue === 'true',
            editable: d.editable,
            supportsCompanyOverride: d.supportedScope === 'BOTH',
            lockedByMandatoryRestriction: !d.editable && d.mandatorySecurityRestriction,
            effectiveScope: !d.editable ? 'MANDATORY_PLATFORM_RESTRICTION' : 'DEFAULT_CATALOGUE_VALUE',
            evaluationReason: !d.editable
                ? 'Locked by mandatory platform security restriction'
                : 'Evaluated from canonical catalogue default',
            version: 1
        }));
    }

    tbody.innerHTML = flags.map(f => {
        const effBadge = f.enabled
            ? `<span class="ref-badge badge-flag-on">ENABLED</span>`
            : `<span class="ref-badge badge-flag-off">DISABLED</span>`;
        const globalBadge = f.globalEnabled
            ? `<span class="ref-badge badge-flag-on">ON</span>`
            : `<span class="ref-badge badge-flag-off">OFF</span>`;
        const compBadge = f.companyOverrideEnabled === null || f.companyOverrideEnabled === undefined
            ? `<span class="ref-badge badge-inherited">Inherited</span>`
            : (f.companyOverrideEnabled
                ? `<span class="ref-badge badge-overridden">Override: ON</span>`
                : `<span class="ref-badge badge-overridden">Override: OFF</span>`);

        const controls = f.editable && !f.lockedByMandatoryRestriction
            ? `<button class="ref-btn-secondary btn-toggle-flag"
                   data-key="${escapeHtml(f.featureKey)}"
                   data-next="${!f.enabled}"
                   data-scope="${companyId && f.supportsCompanyOverride ? 'COMPANY' : 'PLATFORM'}"
                   data-company="${companyId || ''}"
                   style="padding:4px 10px;font-size:12px;">
                   Set ${f.enabled ? 'OFF' : 'ON'} (${companyId && f.supportsCompanyOverride ? 'Company' : 'Global'})
               </button>`
            : `<span class="ref-badge badge-locked">LOCKED BY SECURITY POLICY</span>`;

        return `
            <tr>
                <td>
                    <div style="font-weight:600;color:#0f172a;">${escapeHtml(f.displayName)}</div>
                    <code style="font-size:11px;color:#475569;">${escapeHtml(f.featureKey)}</code>
                </td>
                <td>${effBadge}</td>
                <td>${globalBadge}</td>
                <td>${compBadge}</td>
                <td><code>${f.defaultEnabled ? 'true' : 'false'}</code></td>
                <td>
                    <div><strong>${escapeHtml(f.effectiveScope)}</strong></div>
                    <div style="font-size:11px;color:#64748b;">${escapeHtml(f.evaluationReason)}</div>
                </td>
                <td>v${escapeHtml(f.version ?? 1)}</td>
                <td>${controls}</td>
            </tr>
        `;
    }).join('');

    tbody.querySelectorAll('.btn-toggle-flag').forEach(btn => {
        btn.addEventListener('click', async () => {
            const featureKey = btn.getAttribute('data-key');
            const nextVal = btn.getAttribute('data-next');
            const scope = btn.getAttribute('data-scope');
            const compStr = btn.getAttribute('data-company');
            try {
                await referralConfigApi.updateConfiguration({
                    configKey: featureKey,
                    scope,
                    companyId: scope === 'COMPANY' && compStr ? Number(compStr) : null,
                    value: nextVal,
                    changeReason: `Toggled feature flag ${featureKey} to ${nextVal} via Feature Flag Console`
                });
                showAlert(`Feature flag '${featureKey}' updated to ${nextVal} (${scope}).`, 'success');
                await loadFeatureFlags();
                await loadEffectiveConfigurations();
            } catch (err) {
                showAlert(`Feature flag update rejected: ${err.message}`, 'error');
            }
        });
    });
}

async function handleBatchSubmit() {
    const scope = document.getElementById('batch-scope')?.value || 'COMPANY';
    const compVal = document.getElementById('batch-company-id')?.value;
    const companyId = scope === 'COMPANY' && compVal ? Number(compVal) : null;
    const minDays = document.getElementById('batch-min-days')?.value || '7';
    const maxDays = document.getElementById('batch-max-days')?.value || '180';
    const changeReason = document.getElementById('batch-reason')?.value || 'Atomic batch duration update';
    const outputPre = document.getElementById('batch-output-pre');

    try {
        const res = await referralConfigApi.batchUpdateConfigurations({
            scope,
            companyId,
            changeReason,
            updates: [
                { configKey: 'referral.limits.min_campaign_duration_days', scope, companyId, value: String(minDays) },
                { configKey: 'referral.limits.max_campaign_duration_days', scope, companyId, value: String(maxDays) }
            ]
        });
        if (outputPre) {
            outputPre.textContent = JSON.stringify(res, null, 2);
        }
        showAlert('Atomic batch configuration update succeeded.', 'success');
        await loadEffectiveConfigurations();
    } catch (err) {
        if (outputPre) {
            outputPre.textContent = JSON.stringify({
                atomicRollbackConfirmed: true,
                status: err.status || 400,
                code: err.code || 'REFERRAL_VALIDATION_FAILED',
                message: err.message,
                fieldErrors: err.fieldErrors || {}
            }, null, 2);
        }
        showAlert(`Atomic batch rejected (no partial changes applied): ${err.message}`, 'error');
    }
}

async function loadConfigurationHistory() {
    const tbody = document.getElementById('config-history-tbody');
    if (!tbody) return;

    const compVal = document.getElementById('history-company-id')?.value;
    const keyVal = document.getElementById('history-config-key')?.value;

    try {
        const res = await referralConfigApi.getConfigurationHistory({
            companyId: compVal ? Number(compVal) : null,
            configKey: keyVal || null,
            page: 0,
            size: 20
        });
        const content = res?.data?.content || [];
        if (content.length === 0) {
            tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;color:#64748b;">No configuration change events recorded in scope yet.</td></tr>`;
            return;
        }
        tbody.innerHTML = content.map(evt => `
            <tr>
                <td style="font-size:12px;">${escapeHtml(evt.occurredAt || 'Recent')}</td>
                <td><span class="ref-badge">${escapeHtml(evt.eventType)}</span></td>
                <td><code>${escapeHtml(evt.resourceType)}</code></td>
                <td>${evt.companyId ? `#${escapeHtml(evt.companyId)}` : 'PLATFORM'}</td>
                <td>
                    <div><strong>${escapeHtml(evt.actorDisplayName)}</strong></div>
                    <div style="font-size:11px;color:#64748b;">${escapeHtml(evt.actorRole)}</div>
                </td>
                <td>${escapeHtml(evt.changeSummary)}</td>
                <td>${escapeHtml(evt.adminReason || '—')}</td>
                <td><code style="font-size:11px;">${escapeHtml(evt.correlationId || '—')}</code></td>
            </tr>
        `).join('');
    } catch (err) {
        tbody.innerHTML = `<tr><td colspan="8" style="text-align:center;color:#64748b;">Configuration audit history requires active session permissions (${escapeHtml(err.message)}).</td></tr>`;
    }
}

function initTabs() {
    const buttons = document.querySelectorAll('.ref-tab-btn');
    buttons.forEach(btn => {
        btn.addEventListener('click', () => {
            const target = btn.getAttribute('data-tab');
            buttons.forEach(b => {
                b.classList.toggle('active', b === btn);
                b.setAttribute('aria-selected', b === btn ? 'true' : 'false');
            });
            document.querySelectorAll('.ref-tab-content').forEach(panel => {
                const isMatch = panel.id === `tab-content-${target}`;
                panel.classList.toggle('active', isMatch);
                panel.style.display = isMatch ? 'block' : 'none';
            });
        });
    });
}

export function initReferralConfigurationConsole() {
    if (typeof document === 'undefined') return;
    initTabs();

    document.getElementById('ref-btn-refresh')?.addEventListener('click', () => {
        loadOverview();
        loadEffectiveConfigurations();
        loadFeatureFlags();
        loadConfigurationHistory();
    });

    document.getElementById('btn-apply-config-filters')?.addEventListener('click', () => {
        loadOverview();
        loadEffectiveConfigurations();
    });

    document.getElementById('btn-reset-config-filters')?.addEventListener('click', () => {
        const comp = document.getElementById('filter-company-id');
        const cat = document.getElementById('filter-category');
        const search = document.getElementById('filter-search');
        if (comp) comp.value = '';
        if (cat) cat.value = '';
        if (search) search.value = '';
        loadEffectiveConfigurations();
    });

    document.getElementById('editor-drawer-close')?.addEventListener('click', closeEditorDrawer);
    document.getElementById('btn-cancel-config')?.addEventListener('click', closeEditorDrawer);
    document.getElementById('config-drawer-backdrop')?.addEventListener('click', closeEditorDrawer);
    document.getElementById('btn-save-config')?.addEventListener('click', handleSaveEditorClick);

    document.getElementById('btn-confirm-cancel')?.addEventListener('click', () => {
        pendingSavePayload = null;
        document.getElementById('config-confirm-modal')?.classList.remove('open');
    });
    document.getElementById('btn-confirm-proceed')?.addEventListener('click', async () => {
        if (pendingSavePayload) {
            await executeConfigurationSave(pendingSavePayload);
        }
    });

    document.getElementById('btn-load-flags')?.addEventListener('click', loadFeatureFlags);
    document.getElementById('btn-submit-batch')?.addEventListener('click', handleBatchSubmit);
    document.getElementById('btn-load-history')?.addEventListener('click', loadConfigurationHistory);

    loadOverview();
    loadEffectiveConfigurations();
    loadFeatureFlags();
    loadConfigurationHistory();
}

if (typeof document !== 'undefined') {
    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', initReferralConfigurationConsole);
    } else {
        initReferralConfigurationConsole();
    }
}

