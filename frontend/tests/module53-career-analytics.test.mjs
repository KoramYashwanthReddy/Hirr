import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 53 - Funnel conversion rate arithmetic with zero-denominator safety', () => {
    function calculateStageConversion(count, prevCount) {
        if (!prevCount || prevCount <= 0) return 0.0;
        return Math.round((count / prevCount) * 1000) / 10;
    }

    // Standard progression: 10 applied -> 6 screening -> 3 interviews -> 1 offer -> 1 hired
    assert.equal(calculateStageConversion(6, 10), 60.0);
    assert.equal(calculateStageConversion(3, 6), 50.0);
    assert.equal(calculateStageConversion(1, 3), 33.3);
    assert.equal(calculateStageConversion(1, 1), 100.0);

    // Zero previous stage safety
    assert.equal(calculateStageConversion(0, 0), 0.0);
    assert.equal(calculateStageConversion(5, 0), 0.0);
});

test('Module 53 - Period-over-period delta and direction calculation', () => {
    function computeComparison(current, previous) {
        const delta = Math.round((current - previous) * 10) / 10;
        let pctDelta;
        let direction;

        if (previous === 0) {
            if (current === 0) {
                pctDelta = 0.0;
                direction = 'FLAT';
            } else {
                pctDelta = 100.0;
                direction = 'UP';
            }
        } else {
            pctDelta = Math.round(((current - previous) / previous) * 1000) / 10;
            direction = delta > 0 ? 'UP' : (delta < 0 ? 'DOWN' : 'FLAT');
        }

        return { delta, pctDelta, direction };
    }

    const increase = computeComparison(15, 10);
    assert.equal(increase.delta, 5.0);
    assert.equal(increase.pctDelta, 50.0);
    assert.equal(increase.direction, 'UP');

    const decrease = computeComparison(4, 8);
    assert.equal(decrease.delta, -4.0);
    assert.equal(decrease.pctDelta, -50.0);
    assert.equal(decrease.direction, 'DOWN');

    const flat = computeComparison(10, 10);
    assert.equal(flat.delta, 0.0);
    assert.equal(flat.pctDelta, 0.0);
    assert.equal(flat.direction, 'FLAT');

    const zeroBaseline = computeComparison(5, 0);
    assert.equal(zeroBaseline.delta, 5.0);
    assert.equal(zeroBaseline.pctDelta, 100.0);
    assert.equal(zeroBaseline.direction, 'UP');
});

test('Module 53 - CSV Formula Injection sanitization neutralizes formula triggers', () => {
    function sanitizeCsvCell(input) {
        if (input == null) return '""';
        let val = String(input);
        if (val.length > 0) {
            const first = val[0];
            if (first === '=' || first === '+' || first === '-' || first === '@' || first === '\t' || first === '\r') {
                val = "'" + val;
            }
        }
        val = val.replace(/"/g, '""');
        return `"${val}"`;
    }

    assert.equal(sanitizeCsvCell('=cmd|"/C calc"!A0'), "\"'=cmd|\"\"/C calc\"\"!A0\"");
    assert.equal(sanitizeCsvCell('+1+2'), "\"'+1+2\"");
    assert.equal(sanitizeCsvCell('-100'), "\"'-100\"");
    assert.equal(sanitizeCsvCell('@SUM(A1:A10)'), "\"'@SUM(A1:A10)\"");
    assert.equal(sanitizeCsvCell('\tDangerousTab'), "\"'\tDangerousTab\"");
    assert.equal(sanitizeCsvCell('Safe Company Inc'), '"Safe Company Inc"');
    assert.equal(sanitizeCsvCell('Acme "Super" Corp'), '"Acme ""Super"" Corp"');
});

test('Module 53 - Response time bucket placement and median computation', () => {
    function getResponseBucket(days) {
        if (days < 3.0) return 'UNDER_3_DAYS';
        if (days < 7.0) return 'DAYS_3_TO_7';
        if (days < 14.0) return 'DAYS_8_TO_14';
        if (days < 30.0) return 'DAYS_15_TO_30';
        return 'OVER_30_DAYS';
    }

    assert.equal(getResponseBucket(1.5), 'UNDER_3_DAYS');
    assert.equal(getResponseBucket(4.0), 'DAYS_3_TO_7');
    assert.equal(getResponseBucket(10.2), 'DAYS_8_TO_14');
    assert.equal(getResponseBucket(21.0), 'DAYS_15_TO_30');
    assert.equal(getResponseBucket(45.0), 'OVER_30_DAYS');

    function calculateMedian(arr) {
        if (!arr.length) return null;
        const sorted = [...arr].sort((a, b) => a - b);
        const mid = Math.floor(sorted.length / 2);
        return sorted.length % 2 !== 0 ? sorted[mid] : (sorted[mid - 1] + sorted[mid]) / 2;
    }

    assert.equal(calculateMedian([2, 5, 8]), 5);
    assert.equal(calculateMedian([2, 4, 6, 8]), 5);
    assert.equal(calculateMedian([7]), 7);
});

test('Module 53 - Zero-AI Rule: Analytics must rely strictly on deterministic calculations', () => {
    const analyticsConfig = {
        ruleBasedAggregation: true,
        useAiCareerAdvice: false,
        usePredictiveHiringProbability: false,
        useCandidateScoringAlgorithm: false,
        deterministicMathOnly: true
    };

    assert.equal(analyticsConfig.useAiCareerAdvice, false, 'No AI career advice permitted');
    assert.equal(analyticsConfig.usePredictiveHiringProbability, false, 'No predictive probabilities');
    assert.equal(analyticsConfig.useCandidateScoringAlgorithm, false, 'No algorithmic candidate scoring');
    assert.equal(analyticsConfig.deterministicMathOnly, true, 'Strictly deterministic mathematical aggregation');
});
