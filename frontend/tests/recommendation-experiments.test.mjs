import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 25: Experiment lifecycle states and transition validity', () => {
    const validTransitions = {
        DRAFT: ['READY'],
        READY: ['RUNNING', 'CANCELLED'],
        RUNNING: ['PAUSED', 'COMPLETED', 'CANCELLED'],
        PAUSED: ['RUNNING', 'COMPLETED', 'CANCELLED'],
        COMPLETED: ['ARCHIVED'],
        CANCELLED: ['ARCHIVED'],
        ARCHIVED: []
    };

    function canTransition(from, to) {
        return (validTransitions[from] || []).includes(to);
    }

    assert.ok(canTransition('DRAFT', 'READY'));
    assert.ok(canTransition('READY', 'RUNNING'));
    assert.ok(canTransition('RUNNING', 'PAUSED'));
    assert.ok(canTransition('PAUSED', 'RUNNING'));
    assert.ok(canTransition('RUNNING', 'COMPLETED'));
    assert.ok(canTransition('RUNNING', 'CANCELLED'));
    assert.ok(canTransition('COMPLETED', 'ARCHIVED'));
    assert.ok(canTransition('CANCELLED', 'ARCHIVED'));

    // Invalid transitions
    assert.strictEqual(canTransition('DRAFT', 'RUNNING'), false, 'Cannot bypass READY state');
    assert.strictEqual(canTransition('ARCHIVED', 'RUNNING'), false, 'Cannot reactivate archived experiment');
    assert.strictEqual(canTransition('COMPLETED', 'RUNNING'), false, 'Cannot resume completed experiment');
});

test('Module 25: Deterministic assignment hashing stability and traffic distribution', () => {
    function calculateDeterministicBucket(str) {
        let hash = 0;
        for (let i = 0; i < str.length; i++) {
            hash = ((hash << 5) - hash) + str.charCodeAt(i);
            hash |= 0; // Convert to 32bit integer
        }
        return Math.abs(hash) % 10000;
    }

    function assignVariant(experimentKey, unitId, variants) {
        const bucket = calculateDeterministicBucket(`${experimentKey}:${unitId}`);
        const point = bucket / 100.0; // 0.00 to 99.99

        let cumulative = 0.0;
        for (const v of variants) {
            cumulative += v.trafficAllocation;
            if (point < cumulative) {
                return v.variantKey;
            }
        }
        return variants[variants.length - 1].variantKey;
    }

    const variants = [
        { variantKey: 'CONTROL', trafficAllocation: 50.0 },
        { variantKey: 'VARIANT_A', trafficAllocation: 25.0 },
        { variantKey: 'VARIANT_B', trafficAllocation: 25.0 }
    ];

    // 1. Stability across multiple invocations for the exact same unit
    const assignment1 = assignVariant('EXP-JOB-FRESHNESS', 'USER:1042', variants);
    const assignment2 = assignVariant('EXP-JOB-FRESHNESS', 'USER:1042', variants);
    const assignment3 = assignVariant('EXP-JOB-FRESHNESS', 'USER:1042', variants);
    assert.strictEqual(assignment1, assignment2);
    assert.strictEqual(assignment2, assignment3);

    // 2. Statistical distribution across 10,000 synthetic units
    const counts = { CONTROL: 0, VARIANT_A: 0, VARIANT_B: 0 };
    for (let i = 0; i < 10000; i++) {
        const v = assignVariant('EXP-JOB-FRESHNESS', `USER:${i}`, variants);
        counts[v]++;
    }

    const controlRatio = counts.CONTROL / 10000;
    const v1Ratio = counts.VARIANT_A / 10000;
    const v2Ratio = counts.VARIANT_B / 10000;

    // Tolerance within +/- 3% of target allocations
    assert.ok(Math.abs(controlRatio - 0.50) < 0.03, `Control allocation expected ~50%, got ${controlRatio * 100}%`);
    assert.ok(Math.abs(v1Ratio - 0.25) < 0.03, `Variant A allocation expected ~25%, got ${v1Ratio * 100}%`);
    assert.ok(Math.abs(v2Ratio - 0.25) < 0.03, `Variant B allocation expected ~25%, got ${v2Ratio * 100}%`);
});

test('Module 25: Statistical evaluation two-proportion Z-test and 95% Confidence Interval', () => {
    function evaluateTwoProportions(n1, x1, n2, x2) {
        const p1 = x1 / n1;
        const p2 = x2 / n2;
        const diff = p1 - p2;
        const relLift = p2 > 0 ? (diff / p2) * 100.0 : 0;

        const pPool = (x1 + x2) / (n1 + n2);
        const se = Math.sqrt(pPool * (1 - pPool) * ((1 / n1) + (1 / n2)));
        const zScore = se > 0 ? diff / se : 0;

        // Two-tailed p-value standard normal approximation
        const absZ = Math.abs(zScore);
        const t = 1.0 / (1.0 + 0.2316419 * absZ);
        const d = 0.3989422804014327 * Math.exp(-absZ * absZ / 2.0);
        const p = d * t * (0.319381530 + t * (-0.356563782 + t * (1.781477937 + t * (-1.821255978 + t * 1.330274429))));
        const pValue = 2.0 * p;

        // 95% Wald confidence interval
        const seDiff = Math.sqrt(((p1 * (1 - p1)) / n1) + ((p2 * (1 - p2)) / n2));
        const ciLower = diff - 1.96 * seDiff;
        const ciUpper = diff + 1.96 * seDiff;

        return {
            diff,
            relLift,
            zScore,
            pValue,
            ciLower,
            ciUpper,
            statisticallySignificant: pValue < 0.05
        };
    }

    // Control: n=1000, conv=100 (10.0%)
    // Treatment: n=1000, conv=140 (14.0%) -> Lift = +40.0% relative, diff = +0.04
    const result = evaluateTwoProportions(1000, 140, 1000, 100);

    assert.strictEqual(Math.round(result.diff * 100), 4, 'Difference should be 4%');
    assert.strictEqual(Math.round(result.relLift), 40, 'Relative lift should be +40%');
    assert.ok(result.zScore > 2.5, `Z-score should exceed critical threshold 1.96 (got ${result.zScore.toFixed(2)})`);
    assert.ok(result.pValue < 0.01, `P-value should be highly significant < 0.01 (got ${result.pValue.toFixed(4)})`);
    assert.strictEqual(result.statisticallySignificant, true);
    assert.ok(result.ciLower > 0, '95% CI lower bound should be strictly positive');
});

test('Module 25: Guardrail validation stops rollout upon SLA or error breach', () => {
    function checkGuardrails(p95Latency, errorRate, dismissalRate, thresholds) {
        const latencyPassed = p95Latency <= thresholds.maxP95LatencyMs;
        const errorPassed = errorRate <= thresholds.maxErrorRate;
        const dismissalPassed = dismissalRate <= thresholds.maxDismissalRate;
        const allPassed = latencyPassed && errorPassed && dismissalPassed;

        let breachDetails = null;
        if (!latencyPassed) breachDetails = `P95 latency breach (${p95Latency}ms > ${thresholds.maxP95LatencyMs}ms)`;
        else if (!errorPassed) breachDetails = `Error rate breach (${errorRate} > ${thresholds.maxErrorRate})`;
        else if (!dismissalPassed) breachDetails = `Dismissal rate breach (${dismissalRate} > ${thresholds.maxDismissalRate})`;

        return { allPassed, breachDetails };
    }

    const thresholds = {
        maxP95LatencyMs: 150.0,
        maxErrorRate: 0.05,
        maxDismissalRate: 0.20
    };

    // Case 1: All healthy
    const healthy = checkGuardrails(120.0, 0.01, 0.08, thresholds);
    assert.strictEqual(healthy.allPassed, true);
    assert.strictEqual(healthy.breachDetails, null);

    // Case 2: Latency spike breach
    const latencyBreach = checkGuardrails(195.0, 0.01, 0.08, thresholds);
    assert.strictEqual(latencyBreach.allPassed, false);
    assert.ok(latencyBreach.breachDetails.includes('P95 latency breach'));

    // Case 3: Error spike breach
    const errorBreach = checkGuardrails(120.0, 0.08, 0.08, thresholds);
    assert.strictEqual(errorBreach.allPassed, false);
    assert.ok(errorBreach.breachDetails.includes('Error rate breach'));
});

test('Module 25: Exposure deduplication and distinction between assignment and visibility', () => {
    const exposures = new Set();

    function recordExposure(experimentId, trackingId, targetId) {
        const dedupKey = `${experimentId}:${trackingId}:${targetId}`;
        if (exposures.has(dedupKey)) {
            return false; // deduplicated
        }
        exposures.add(dedupKey);
        return true;
    }

    // First exposure
    assert.strictEqual(recordExposure(1, 'TRK-100', 555), true);
    // Duplicate exposure (same tracking event and recommendation item)
    assert.strictEqual(recordExposure(1, 'TRK-100', 555), false);
    // Different recommendation item under same session
    assert.strictEqual(recordExposure(1, 'TRK-100', 556), true);
    // Different session
    assert.strictEqual(recordExposure(1, 'TRK-101', 555), true);
});
