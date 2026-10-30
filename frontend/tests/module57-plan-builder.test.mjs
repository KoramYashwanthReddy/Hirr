import { test, describe } from 'node:test';
import assert from 'node:assert/strict';

describe('Module 57 - Super Admin Dynamic Subscription Plan Builder JS Tests', () => {

    test('should accurately calculate configuration diffs between original and draft states', () => {
        function computeChangeType(curr, proposed) {
            const currEnabled = Boolean(curr.enabled);
            const propEnabled = Boolean(proposed.enabled);

            if (!currEnabled && propEnabled) return 'ENABLED';
            if (currEnabled && !propEnabled) return 'DISABLED';
            if (currEnabled && propEnabled) {
                if (curr.isUnlimited !== proposed.isUnlimited) return 'UNLIMITED_CHANGED';
                if (!proposed.isUnlimited && curr.numericLimit !== proposed.numericLimit) return 'LIMIT_CHANGED';
                if (curr.structuredConfigJson !== proposed.structuredConfigJson) return 'CONFIG_CHANGED';
            }
            return 'UNCHANGED';
        }

        // Test 1: Disabled to Enabled
        assert.equal(computeChangeType({ enabled: false }, { enabled: true }), 'ENABLED');

        // Test 2: Enabled to Disabled
        assert.equal(computeChangeType({ enabled: true }, { enabled: false }), 'DISABLED');

        // Test 3: Limit changed
        assert.equal(computeChangeType(
            { enabled: true, isUnlimited: false, numericLimit: 10 },
            { enabled: true, isUnlimited: false, numericLimit: 25 }
        ), 'LIMIT_CHANGED');

        // Test 4: Unlimited toggled
        assert.equal(computeChangeType(
            { enabled: true, isUnlimited: false, numericLimit: 10 },
            { enabled: true, isUnlimited: true }
        ), 'UNLIMITED_CHANGED');

        // Test 5: Unchanged
        assert.equal(computeChangeType(
            { enabled: true, isUnlimited: false, numericLimit: 10 },
            { enabled: true, isUnlimited: false, numericLimit: 10 }
        ), 'UNCHANGED');
    });

    test('should dynamically evaluate prerequisite dependency satisfaction', () => {
        function checkDependencies(feature, draftConfigMap) {
            if (!feature.dependencies || feature.dependencies.length === 0) return true;
            return feature.dependencies.every(depKey => {
                const dep = draftConfigMap.get(depKey);
                return dep && Boolean(dep.enabled);
            });
        }

        const draftMap = new Map([
            ['platform.auth.basic', { enabled: true }],
            ['candidate.applications.submission', { enabled: false }],
            ['candidate.career.analytics', { enabled: true }]
        ]);

        const submissionFeature = { dependencies: ['platform.auth.basic'] };
        const analyticsFeature = { dependencies: ['candidate.applications.submission'] };

        assert.equal(checkDependencies(submissionFeature, draftMap), true);
        assert.equal(checkDependencies(analyticsFeature, draftMap), false);
    });

    test('should validate numeric limits against declared schema bounds', () => {
        function validateNumeric(limit, isUnlimited, schema) {
            if (isUnlimited) {
                if (!schema.allowUnlimited) return 'Unlimited not permitted';
                return null;
            }
            if (limit === null || limit === undefined) return 'Limit required';
            if (limit < 0) return 'Limit cannot be negative';
            if (schema.minimum !== undefined && limit < schema.minimum) return `Below minimum (${schema.minimum})`;
            if (schema.maximum !== undefined && limit > schema.maximum) return `Exceeds maximum (${schema.maximum})`;
            return null;
        }

        const schema = { minimum: 1, maximum: 500, allowUnlimited: true };

        assert.equal(validateNumeric(25, false, schema), null);
        assert.equal(validateNumeric(null, true, schema), null);
        assert.equal(validateNumeric(-5, false, schema), 'Limit cannot be negative');
        assert.equal(validateNumeric(0, false, schema), 'Below minimum (1)');
        assert.equal(validateNumeric(1000, false, schema), 'Exceeds maximum (500)');

        const noUnlimitedSchema = { minimum: 1, maximum: 100, allowUnlimited: false };
        assert.equal(validateNumeric(null, true, noUnlimitedSchema), 'Unlimited not permitted');
    });

    test('should format plan comparison cell representations cleanly', () => {
        function formatCompareVal(enabled, limit, unlimited) {
            if (!enabled) return 'Disabled';
            if (unlimited) return 'Unlimited';
            if (limit !== null && limit !== undefined) return String(limit);
            return 'Enabled';
        }

        assert.equal(formatCompareVal(false, null, false), 'Disabled');
        assert.equal(formatCompareVal(true, null, true), 'Unlimited');
        assert.equal(formatCompareVal(true, 50, false), '50');
        assert.equal(formatCompareVal(true, null, false), 'Enabled');
    });
});

