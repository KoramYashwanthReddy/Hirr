import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

/**
 * MODULE 28: JOB ANALYTICS, HIRING FUNNEL & ACCOUNTABILITY REPORTING
 * Frontend calculation, conversion formulas, date range validation,
 * and CSV formula injection sanitization unit test suite.
 */

// Formula & conversion helpers
function calcPercentage(numerator, denominator) {
    if (!denominator || denominator <= 0) {
        return 0.0;
    }
    return Math.round(((numerator / denominator) * 100) * 100) / 100;
}

function calculateGrowthRate(current, previous) {
    if (!previous || previous <= 0) {
        return 0.0;
    }
    return Math.round((((current - previous) / previous) * 100) * 100) / 100;
}

function sanitizeForCsv(value) {
    if (value === null || value === undefined || value === '') {
        return '';
    }
    const firstChar = value.charAt(0);
    let result = value;
    if (firstChar === '=' || firstChar === '+' || firstChar === '-' || firstChar === '@' || firstChar === '\t' || firstChar === '\r') {
        result = "'" + value;
    }
    if (result.includes(',') || result.includes('"') || result.includes('\n') || result.includes('\r')) {
        result = '"' + result.replace(/"/g, '""') + '"';
    }
    return result;
}

function validateDateRange(fromStr, toStr) {
    if (!fromStr || !toStr) {
        return { valid: true };
    }
    const from = new Date(fromStr);
    const to = new Date(toStr);
    if (isNaN(from.getTime()) || isNaN(to.getTime())) {
        return { valid: false, error: 'Invalid ISO date format' };
    }
    if (from > to) {
        return { valid: false, error: 'Start date cannot be after end date' };
    }
    const maxDays = 730; // 2 years maximum interval
    const diffDays = Math.floor((to - from) / (1000 * 60 * 60 * 24));
    if (diffDays > maxDays) {
        return { valid: false, error: 'Requested interval exceeds 2 years limit' };
    }
    return { valid: true, diffDays };
}

function filterRecruiterAccess(userRole, callerUserId, requestedRecruiterId) {
    const isElevated = userRole === 'COMPANY_OWNER' || userRole === 'COMPANY_ADMIN' || userRole === 'ADMIN' || userRole === 'SUPER_ADMIN';
    if (isElevated) {
        return requestedRecruiterId; // allowed to see requested or all
    }
    // Regular recruiter or team member is strictly scoped to own userId
    return callerUserId;
}

describe('Module 28 - Analytics & Hiring Funnel Logic', () => {

    describe('Conversion Rate & Metric Formulas', () => {
        it('calculates view-to-application rate accurately with valid numbers', () => {
            const views = 500;
            const applications = 25;
            const rate = calcPercentage(applications, views);
            assert.strictEqual(rate, 5.0);
        });

        it('safely handles zero denominator without producing NaN or Infinity', () => {
            const views = 0;
            const applications = 0;
            const rate = calcPercentage(applications, views);
            assert.strictEqual(rate, 0.0);
            assert.ok(!isNaN(rate));
            assert.ok(isFinite(rate));
        });

        it('calculates full hiring funnel conversion percentages correctly', () => {
            const totalApps = 100;
            const screening = 60;
            const interviews = 30;
            const offers = 10;
            const hires = 8;

            assert.strictEqual(calcPercentage(screening, totalApps), 60.0);
            assert.strictEqual(calcPercentage(interviews, totalApps), 30.0);
            assert.strictEqual(calcPercentage(offers, interviews), 33.33);
            assert.strictEqual(calcPercentage(hires, offers), 80.0);
            assert.strictEqual(calcPercentage(hires, totalApps), 8.0);
        });

        it('computes period-over-period growth rates and contractions', () => {
            // Growth
            assert.strictEqual(calculateGrowthRate(150, 100), 50.0);
            // Contraction
            assert.strictEqual(calculateGrowthRate(80, 100), -20.0);
            // Zero baseline
            assert.strictEqual(calculateGrowthRate(50, 0), 0.0);
        });
    });

    describe('Date Range Controls & Boundary Validation', () => {
        it('accepts valid date ranges within reasonable bounds', () => {
            const result = validateDateRange('2026-01-01', '2026-01-31');
            assert.strictEqual(result.valid, true);
            assert.strictEqual(result.diffDays, 30);
        });

        it('rejects inverted date ranges where start is after end', () => {
            const result = validateDateRange('2026-02-15', '2026-02-01');
            assert.strictEqual(result.valid, false);
            assert.match(result.error, /Start date cannot be after end date/);
        });

        it('rejects malformed or invalid date strings', () => {
            const result = validateDateRange('invalid-date', '2026-02-01');
            assert.strictEqual(result.valid, false);
            assert.match(result.error, /Invalid ISO date format/);
        });

        it('rejects intervals exceeding maximum allowed threshold (730 days)', () => {
            const result = validateDateRange('2020-01-01', '2026-01-01');
            assert.strictEqual(result.valid, false);
            assert.match(result.error, /Requested interval exceeds 2 years limit/);
        });
    });

    describe('CSV Formula Injection Defense', () => {
        it('neutralizes dangerous formula triggers (=, +, -, @)', () => {
            assert.strictEqual(sanitizeForCsv('=cmd|’ /C calc’!A0'), "'=cmd|’ /C calc’!A0");
            assert.strictEqual(sanitizeForCsv('+12345'), "'+12345");
            assert.strictEqual(sanitizeForCsv('-20% discount'), "'-20% discount");
            assert.strictEqual(sanitizeForCsv('@SUM(A1:A10)'), "'@SUM(A1:A10)");
        });

        it('neutralizes tab and carriage return injection vectors', () => {
            assert.strictEqual(sanitizeForCsv('\t=1+1'), "'\t=1+1");
            assert.strictEqual(sanitizeForCsv('\r=2+2'), "\"'\r=2+2\"");
        });

        it('escapes standard CSV commas and quotes without adding formula ticks', () => {
            assert.strictEqual(sanitizeForCsv('Senior Staff Engineer, Platform'), '"Senior Staff Engineer, Platform"');
            assert.strictEqual(sanitizeForCsv('Role with "quotes" inside'), '"Role with ""quotes"" inside"');
        });
    });

    describe('Role-Based Scoping & Accountability', () => {
        it('allows Company Owner and Admin to view arbitrary recruiter workload', () => {
            const targetRecruiter = 42;
            assert.strictEqual(filterRecruiterAccess('COMPANY_OWNER', 10, targetRecruiter), 42);
            assert.strictEqual(filterRecruiterAccess('COMPANY_ADMIN', 10, targetRecruiter), 42);
            assert.strictEqual(filterRecruiterAccess('SUPER_ADMIN', 1, targetRecruiter), 42);
        });

        it('restricts regular Recruiter to strictly their own userId', () => {
            const callerUserId = 77;
            const requestedOtherRecruiter = 99;
            assert.strictEqual(filterRecruiterAccess('RECRUITER', callerUserId, requestedOtherRecruiter), 77);
            assert.strictEqual(filterRecruiterAccess('HIRING_MANAGER', callerUserId, requestedOtherRecruiter), 77);
        });
    });
});
