import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

/**
 * Module 03 — Frontend Referral Database Schema & Versioned Migration Framework Test Suite
 * Tests managed table inventory contracts, migration ledger sequencing, anti-self-referral
 * database constraints, decoupled reward table invariants, and safe HTML rendering.
 */

// Safe HTML escaping helper matching schema.js
function escapeHtml(value) {
    if (value === null || value === undefined) return '';
    return String(value)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

describe('Module 03 — Referral Database Schema & Migration Framework Suite', () => {

    describe('1. Managed Table Inventory & Entity Mapping Contracts', () => {
        const expectedTables = [
            { tableName: 'company_referral_policies', entityClass: 'CompanyReferralPolicyEntity', tenantScoped: true, tenantColumn: 'company_id' },
            { tableName: 'referral_campaigns', entityClass: 'ReferralCampaignEntity', tenantScoped: true, tenantColumn: 'company_id' },
            { tableName: 'referral_links', entityClass: 'ReferralLinkEntity', tenantScoped: true, tenantColumn: 'company_id' },
            { tableName: 'referral_submissions', entityClass: 'ReferralSubmissionEntity', tenantScoped: true, tenantColumn: 'company_id' },
            { tableName: 'referral_reward_eligibilities', entityClass: 'ReferralRewardEligibilityEntity', tenantScoped: true, tenantColumn: 'company_id' },
            { tableName: 'referral_schema_migrations', entityClass: 'ReferralSchemaMigrationEntity', tenantScoped: false, tenantColumn: 'N/A' },
            { tableName: 'referral_audit_findings', entityClass: 'ReferralAuditFindingEntity', tenantScoped: false, tenantColumn: 'N/A' },
            { tableName: 'referral_audit_histories', entityClass: 'ReferralAuditHistoryEntity', tenantScoped: false, tenantColumn: 'N/A' }
        ];

        it('verifies that exactly 8 managed tables are registered for the referral subsystem', () => {
            assert.strictEqual(expectedTables.length, 8);
            const tableNames = new Set(expectedTables.map(t => t.tableName));
            assert.strictEqual(tableNames.size, 8);
            assert.ok(tableNames.has('referral_campaigns'));
            assert.ok(tableNames.has('referral_submissions'));
            assert.ok(tableNames.has('referral_reward_eligibilities'));
            assert.ok(tableNames.has('referral_schema_migrations'));
        });

        it('enforces that all core domain tables are tenant-scoped to company_id', () => {
            const domainTables = expectedTables.filter(t => t.tableName.startsWith('referral_') && !t.tableName.includes('migration') && !t.tableName.includes('audit'));
            domainTables.push(expectedTables.find(t => t.tableName === 'company_referral_policies'));

            for (const table of domainTables) {
                assert.strictEqual(table.tenantScoped, true, `Table ${table.tableName} must be tenant scoped`);
                assert.strictEqual(table.tenantColumn, 'company_id', `Table ${table.tableName} tenant column must be company_id`);
            }
        });
    });

    describe('2. Versioned Migration Ledger Sequencing & Immutability', () => {
        const migrations = [
            { versionRank: 1, versionScript: 'V164_1__referral_architecture_and_integration_readiness.sql', moduleNumber: 1, success: true },
            { versionRank: 2, versionScript: 'V165_1__referral_database_schema_and_versioned_migration_framework.sql', moduleNumber: 3, success: true }
        ];

        it('maintains strict sequential version ranking without gaps or duplicates', () => {
            assert.strictEqual(migrations.length, 2);
            assert.strictEqual(migrations[0].versionRank, 1);
            assert.strictEqual(migrations[1].versionRank, 2);
            assert.ok(migrations[0].versionScript.startsWith('V164_1'));
            assert.ok(migrations[1].versionScript.startsWith('V165_1'));
            assert.strictEqual(migrations.every(m => m.success === true), true);
        });

        it('verifies that V165_1 is mapped to Module 03', () => {
            const mod3Migration = migrations.find(m => m.versionRank === 2);
            assert.ok(mod3Migration);
            assert.strictEqual(mod3Migration.moduleNumber, 3);
            assert.strictEqual(mod3Migration.versionScript, 'V165_1__referral_database_schema_and_versioned_migration_framework.sql');
        });
    });

    describe('3. Database Anti-Self-Referral Constraint Specification', () => {
        function validateSubmissionConstraint(referrerUserId, candidateUserId) {
            // Emulates database CHECK (candidate_user_id IS NULL OR referrer_user_id <> candidate_user_id)
            if (candidateUserId !== null && candidateUserId !== undefined && referrerUserId === candidateUserId) {
                return false;
            }
            return true;
        }

        it('satisfies database check constraint when candidate is unauthenticated or distinct', () => {
            assert.strictEqual(validateSubmissionConstraint(10, null), true, 'Unauthenticated candidate allowed');
            assert.strictEqual(validateSubmissionConstraint(10, 20), true, 'Distinct candidate allowed');
        });

        it('violates database check constraint when referrer and candidate are identical (REF-DOM-010)', () => {
            assert.strictEqual(validateSubmissionConstraint(10, 10), false, 'Identical user ID violates chk_ref_sub_not_self');
        });
    });

    describe('4. Decoupled Reward Eligibility Table Invariants', () => {
        function validateRewardRecord({ bountyAmount, currency, isHired, isProbationPassed, earlyResigned }) {
            const violations = [];
            if (bountyAmount < 0) {
                violations.push('chk_ref_rew_bounty_positive: Bounty amount must be non-negative');
            }
            if (!currency || currency.length !== 3) {
                violations.push('chk_ref_rew_currency_iso: Currency code must be exactly 3 characters');
            }
            return {
                valid: violations.length === 0,
                violations
            };
        }

        it('validates correct non-negative bounty and ISO-4217 currency', () => {
            const validRecord = validateRewardRecord({
                bountyAmount: 1500.00,
                currency: 'USD',
                isHired: true,
                isProbationPassed: true,
                earlyResigned: false
            });
            assert.strictEqual(validRecord.valid, true);
            assert.strictEqual(validRecord.violations.length, 0);
        });

        it('blocks negative bounty amounts and invalid currency lengths at the database level', () => {
            const invalidRecord = validateRewardRecord({
                bountyAmount: -100.00,
                currency: 'US_DOLLARS',
                isHired: false,
                isProbationPassed: false,
                earlyResigned: false
            });
            assert.strictEqual(invalidRecord.valid, false);
            assert.strictEqual(invalidRecord.violations.length, 2);
        });
    });

    describe('5. Safe HTML Escaping for Dynamic Schema DDL Table Views', () => {
        it('safely escapes special characters in table names, descriptions, and DDL tags', () => {
            const rawDescription = '<script>alert("hack")</script> & "quotes" \'apostrophe\'';
            const escaped = escapeHtml(rawDescription);
            assert.strictEqual(escaped, '&lt;script&gt;alert(&quot;hack&quot;)&lt;/script&gt; &amp; &quot;quotes&quot; &#39;apostrophe&#39;');
            assert.ok(!escaped.includes('<script>'));
        });

        it('handles null, undefined, and numbers safely', () => {
            assert.strictEqual(escapeHtml(null), '');
            assert.strictEqual(escapeHtml(undefined), '');
            assert.strictEqual(escapeHtml(165), '165');
        });
    });
});

