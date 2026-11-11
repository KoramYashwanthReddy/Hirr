/**
 * HirrApp — Module 08: Referral Configuration Management & Feature Flag Framework
 * Automated Frontend Test Suite
 */
import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import { fileURLToPath } from 'node:url';

import {
    CANONICAL_CONFIG_CATALOGUE,
    escapeHtml,
    validateConfigInputClient,
    evaluateLocalPrecedence
} from '../app/admin/referral/config.js';
import { referralConfigApi } from '../app/admin/referral/config.api.js';

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);

test('Module 08 — Canonical Configuration Catalogue contains all 17 settings across 5 categories', () => {
    assert.equal(CANONICAL_CONFIG_CATALOGUE.length, 17, 'Should define exactly 17 canonical settings');

    const categories = new Set(CANONICAL_CONFIG_CATALOGUE.map(c => c.category));
    assert.deepEqual(
        Array.from(categories).sort(),
        [
            'ELIGIBILITY_CONTROLS',
            'FEATURE_FLAGS',
            'GENERAL_SETTINGS',
            'OPERATIONAL_CONTROLS',
            'REFERRAL_LIMITS'
        ]
    );

    const featureFlags = CANONICAL_CONFIG_CATALOGUE.filter(c => c.featureFlag === true);
    assert.equal(featureFlags.length, 3, 'Should define 3 feature flags');

    const immutableSettings = CANONICAL_CONFIG_CATALOGUE.filter(c => c.editable === false);
    assert.equal(immutableSettings.length, 3, 'Should define 3 immutable mandatory security settings');
    assert.ok(immutableSettings.some(c => c.configKey === 'referral.eligibility.enforce_anti_self_referral'));
    assert.ok(immutableSettings.some(c => c.configKey === 'referral.operations.safe_fallback_policy'));
    assert.ok(immutableSettings.some(c => c.configKey === 'referral.feature.bounty_disbursement_settlement'));
});

test('Module 08 — validateConfigInputClient enforces type, numeric bounds, enum membership, and immutability', () => {
    // 1. Immutable setting rejection
    const immutableDef = CANONICAL_CONFIG_CATALOGUE.find(
        c => c.configKey === 'referral.eligibility.enforce_anti_self_referral'
    );
    const immutableRes = validateConfigInputClient(immutableDef, 'false', 'PLATFORM', null);
    assert.equal(immutableRes.valid, false);
    assert.match(immutableRes.error, /immutable/i);

    // 2. Integer range validation
    const limitDef = CANONICAL_CONFIG_CATALOGUE.find(
        c => c.configKey === 'referral.limits.max_active_campaigns'
    );
    assert.equal(validateConfigInputClient(limitDef, '50', 'COMPANY', 101).valid, true);
    assert.equal(validateConfigInputClient(limitDef, '0', 'COMPANY', 101).valid, false);
    assert.equal(validateConfigInputClient(limitDef, '500', 'COMPANY', 101).valid, false);
    assert.equal(validateConfigInputClient(limitDef, 'abc', 'COMPANY', 101).valid, false);

    // 3. Scope / companyId validation
    assert.equal(validateConfigInputClient(limitDef, '25', 'COMPANY', '').valid, false);

    // 4. Platform-only scope rejection for COMPANY override
    const maintenanceDef = CANONICAL_CONFIG_CATALOGUE.find(
        c => c.configKey === 'referral.operations.maintenance_mode'
    );
    assert.equal(validateConfigInputClient(maintenanceDef, 'true', 'COMPANY', 101).valid, false);
    assert.equal(validateConfigInputClient(maintenanceDef, 'true', 'PLATFORM', null).valid, true);

    // 5. Enum membership validation
    const attrDef = CANONICAL_CONFIG_CATALOGUE.find(
        c => c.configKey === 'referral.eligibility.default_attribution_model'
    );
    assert.equal(validateConfigInputClient(attrDef, 'FIRST_TOUCH', 'COMPANY', 101).valid, true);
    assert.equal(validateConfigInputClient(attrDef, 'LAST_TOUCH', 'COMPANY', 101).valid, true);
    assert.equal(validateConfigInputClient(attrDef, 'RANDOM_TOUCH', 'COMPANY', 101).valid, false);
});

test('Module 08 — evaluateLocalPrecedence enforces deterministic resolution hierarchy', () => {
    const campaignsFlagDef = CANONICAL_CONFIG_CATALOGUE.find(
        c => c.configKey === 'referral.feature.company_campaigns'
    );

    // 1. Global disable blocks company override
    const blockedByGlobal = evaluateLocalPrecedence(campaignsFlagDef, 'false', 'true', true);
    assert.equal(blockedByGlobal.effectiveValue, 'false');
    assert.equal(blockedByGlobal.effectiveScope, 'PLATFORM_RESTRICTION_OVERRIDE');

    // 2. Company override wins when global platform is enabled
    const overriddenByCompany = evaluateLocalPrecedence(campaignsFlagDef, 'true', 'false', true);
    assert.equal(overriddenByCompany.effectiveValue, 'false');
    assert.equal(overriddenByCompany.effectiveScope, 'COMPANY');

    // 3. Platform configured value wins when no company override exists
    const platformConfigured = evaluateLocalPrecedence(campaignsFlagDef, 'true', null, true);
    assert.equal(platformConfigured.effectiveValue, 'true');
    assert.equal(platformConfigured.effectiveScope, 'PLATFORM');

    // 4. Catalogue default fallback when neither platform nor company row exists
    const catalogueDefault = evaluateLocalPrecedence(campaignsFlagDef, null, null, true);
    assert.equal(catalogueDefault.effectiveValue, 'true');
    assert.equal(catalogueDefault.effectiveScope, 'DEFAULT');

    // 5. Mandatory security lock cannot be overridden
    const immutableDef = CANONICAL_CONFIG_CATALOGUE.find(
        c => c.configKey === 'referral.feature.bounty_disbursement_settlement'
    );
    const securityLocked = evaluateLocalPrecedence(immutableDef, 'true', 'true', true);
    assert.equal(securityLocked.effectiveValue, 'false');
    assert.equal(securityLocked.effectiveScope, 'MANDATORY_PLATFORM_RESTRICTION');
});

test('Module 08 — XSS HTML escaping helper works safely', () => {
    const malicious = '<script>alert("xss")</script>&"\'';
    const escaped = escapeHtml(malicious);
    assert.ok(!escaped.includes('<script>'));
    assert.ok(escaped.includes('&lt;script&gt;'));
});

test('Module 08 — referralConfigApi exports all required REST client methods', () => {
    const requiredMethods = [
        'getOverview',
        'getDefinitions',
        'getDefinitionByKey',
        'getEffectiveConfigurations',
        'getEffectiveConfigurationByKey',
        'updateConfiguration',
        'batchUpdateConfigurations',
        'resetCompanyOverride',
        'getFeatureFlags',
        'evaluateFeatureFlag',
        'getConfigurationHistory'
    ];
    for (const method of requiredMethods) {
        assert.equal(typeof referralConfigApi[method], 'function', `Missing API client method: ${method}`);
    }
});

test('Module 08 — config.html and cross-module consoles have semantic DOM and navigation links', () => {
    const configHtmlPath = path.resolve(__dirname, '../app/admin/referral/config.html');
    const configHtml = fs.readFileSync(configHtmlPath, 'utf8');

    assert.ok(configHtml.includes('id="config-dashboard-tbody"'), 'config.html must include effective settings table body');
    assert.ok(configHtml.includes('id="feature-flags-tbody"'), 'config.html must include feature flags table body');
    assert.ok(configHtml.includes('id="config-history-tbody"'), 'config.html must include configuration history table body');
    assert.ok(configHtml.includes('id="config-editor-drawer"'), 'config.html must include slide-over editor drawer');
    assert.ok(configHtml.includes('id="config-confirm-modal"'), 'config.html must include confirmation modal');

    const consoles = [
        'referral.html',
        'domain.html',
        'schema.html',
        'api.html',
        'permissions.html',
        'isolation.html',
        'audit.html'
    ];
    for (const file of consoles) {
        const content = fs.readFileSync(path.resolve(__dirname, '../app/admin/referral', file), 'utf8');
        assert.ok(
            content.includes('/app/admin/referral/config.html'),
            `${file} should include cross-module navigation link to Module 08 config.html`
        );
    }
});
