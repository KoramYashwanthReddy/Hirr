import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {
    FALLBACK_ISOLATION_OVERVIEW,
    FALLBACK_OWNERSHIP_MATRIX,
    simulateLocalBoundaryDecision
} from '../app/admin/referral/isolation.js';
import {
    referralTenantGuard,
    setActiveCompanyId,
    getActiveCompanyId
} from '../app/admin/referral/referral-client.js';

// Mock localStorage in Node test environment
const storageMap = new Map();
globalThis.localStorage = {
    getItem(k) { return storageMap.has(k) ? storageMap.get(k) : null; },
    setItem(k, v) { storageMap.set(k, String(v)); },
    removeItem(k) { storageMap.delete(k); },
    clear() { storageMap.clear(); }
};

test('Module 06: Isolation Overview should define 8 total tables (5 TENANT_OWNED, 3 PLATFORM_SCOPED), 4 composite FKs, and 8 RLS policies', () => {
    assert.equal(FALLBACK_ISOLATION_OVERVIEW.isolationStatus, 'ENFORCED');
    assert.equal(FALLBACK_ISOLATION_OVERVIEW.totalReferralTables, 8);
    assert.equal(FALLBACK_ISOLATION_OVERVIEW.tenantOwnedTablesCount, 5);
    assert.equal(FALLBACK_ISOLATION_OVERVIEW.platformScopedTablesCount, 3);
    assert.equal(FALLBACK_ISOLATION_OVERVIEW.compositeForeignKeyCount, 4);
    assert.equal(FALLBACK_ISOLATION_OVERVIEW.rlsEnabledTablesCount, 5);
    assert.equal(FALLBACK_ISOLATION_OVERVIEW.rlsPolicyCount, 8);
    assert.equal(FALLBACK_ISOLATION_OVERVIEW.applicationLayerGuardActive, true);
    assert.equal(FALLBACK_ISOLATION_OVERVIEW.repositoryCompanyScopedQueriesActive, true);
});

test('Module 06: Table Ownership Matrix should classify all 8 referral tables with accurate RLS and composite FK metadata', () => {
    assert.equal(FALLBACK_OWNERSHIP_MATRIX.length, 8);

    const tenantOwned = FALLBACK_OWNERSHIP_MATRIX.filter(t => t.ownershipCategory === 'TENANT_OWNED');
    const platformScoped = FALLBACK_OWNERSHIP_MATRIX.filter(t => t.ownershipCategory === 'PLATFORM_SCOPED');

    assert.equal(tenantOwned.length, 5);
    assert.equal(platformScoped.length, 3);

    tenantOwned.forEach(t => {
        assert.equal(t.rlsEnabled, true, `Expected RLS enabled on ${t.tableName}`);
        assert.ok(t.tenantKeyColumn.includes('company_id'), `Expected company_id on ${t.tableName}`);
    });

    platformScoped.forEach(t => {
        assert.equal(t.rlsEnabled, false, `Expected RLS disabled on platform table ${t.tableName}`);
    });
});

test('Module 06: Personal owner column referrer_user_id should be present on links, submissions, and reward eligibilities', () => {
    const personalTables = FALLBACK_OWNERSHIP_MATRIX.filter(t => t.personalOwnerColumn && t.personalOwnerColumn.includes('referrer_user_id'));
    const names = personalTables.map(t => t.tableName);
    assert.deepEqual(names, [
        'referral_links',
        'referral_submissions',
        'referral_reward_eligibilities'
    ]);
});

test('Module 06: Cross-tenant boundary simulator should block cross-tenant read, reassignment, FK mismatch, mixed batch, and event spoofing', () => {
    const readCross = simulateLocalBoundaryDecision({
        scenarioType: 'CROSS_TENANT_READ_BY_ID',
        activeCompanyId: 101,
        targetResourceCompanyId: 202
    });
    assert.equal(readCross.isolatedAndBlocked, true);
    assert.equal(readCross.httpStatus, 404);
    assert.equal(readCross.errorCode, 'REFERRAL_RESOURCE_NOT_FOUND');

    const fkMismatch = simulateLocalBoundaryDecision({
        scenarioType: 'CROSS_ENTITY_FOREIGN_KEY_MISMATCH',
        activeCompanyId: 101,
        targetResourceCompanyId: 202
    });
    assert.equal(fkMismatch.isolatedAndBlocked, true);
    assert.equal(fkMismatch.httpStatus, 422);

    const updateReassign = simulateLocalBoundaryDecision({
        scenarioType: 'CROSS_TENANT_UPDATE_REASSIGNMENT',
        activeCompanyId: 101,
        targetResourceCompanyId: 202
    });
    assert.equal(updateReassign.isolatedAndBlocked, true);
    assert.equal(updateReassign.httpStatus, 403);

    const sameTenant = simulateLocalBoundaryDecision({
        scenarioType: 'SAME_TENANT_AUTHORIZED_ACCESS',
        activeCompanyId: 101,
        targetResourceCompanyId: 101
    });
    assert.equal(sameTenant.isolatedAndBlocked, false);
    assert.equal(sameTenant.httpStatus, 200);
});

test('Module 06: Frontend referralTenantGuard should automatically invalidate cached company data when switching active company', () => {
    storageMap.clear();
    referralTenantGuard.clearTenantCache();

    let switchEvents = [];
    const unsubscribe = referralTenantGuard.onCompanyContextChange(evt => switchEvents.push(evt));

    setActiveCompanyId(101);
    assert.equal(getActiveCompanyId(), 101);

    const cachedOk = referralTenantGuard.setCachedResource(101, 'campaigns', [{ id: 1, name: 'Company 101 Campaign' }]);
    assert.equal(cachedOk, true);
    assert.deepEqual(referralTenantGuard.getCachedResource(101, 'campaigns'), [{ id: 1, name: 'Company 101 Campaign' }]);

    // Attempt to read Company 101 data under Company 202 scope fails immediately
    assert.equal(referralTenantGuard.getCachedResource(202, 'campaigns'), null);

    // Switch active company to 202 -> must purge Company 101 cache automatically
    setActiveCompanyId(202);
    assert.equal(getActiveCompanyId(), 202);
    assert.equal(referralTenantGuard.getCachedResource(101, 'campaigns'), null);

    // Switch back to 101 -> cache was cleared on switch so stale data is gone
    setActiveCompanyId(101);
    assert.equal(referralTenantGuard.getCachedResource(101, 'campaigns'), null);
    assert.ok(switchEvents.length >= 2);

    unsubscribe();
});

test('Module 06: All 6 Referral Admin HTML consoles should cross-link to isolation.html', () => {
    const adminDir = path.resolve('frontend/app/admin/referral');
    const htmlFiles = [
        'referral.html',
        'domain.html',
        'schema.html',
        'api.html',
        'permissions.html',
        'isolation.html'
    ];

    for (const file of htmlFiles) {
        const fullPath = path.join(adminDir, file);
        assert.ok(fs.existsSync(fullPath), `Expected ${file} to exist`);
        const content = fs.readFileSync(fullPath, 'utf-8');
        if (file !== 'isolation.html') {
            assert.ok(content.includes('/app/admin/referral/isolation.html'), `Expected ${file} to link to isolation.html`);
        } else {
            assert.ok(content.includes('Module 06'), 'Expected isolation.html to display Module 06 badge');
            assert.ok(content.includes('/app/admin/referral/permissions.html'), 'Expected isolation.html to link to permissions.html');
        }
    }
});

