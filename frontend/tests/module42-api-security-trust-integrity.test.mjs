import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 42 Frontend: API Error Sanitization prevents SQL and stack trace exposure', () => {
    function sanitizeErrorMessage(rawError) {
        if (!rawError) return 'An unexpected error occurred. Please try again.';
        const lower = String(rawError).toLowerCase();
        if (lower.includes('sql') || lower.includes('syntax error') || lower.includes('jdbc') || lower.includes('hibernate') || lower.includes('exception at')) {
            return 'An error occurred while processing your request. Please try again or contact support.';
        }
        return rawError;
    }

    const sqlError = 'org.postgresql.util.PSQLException: ERROR: syntax error at or near "SELECT"';
    assert.equal(sanitizeErrorMessage(sqlError), 'An error occurred while processing your request. Please try again or contact support.');

    const cleanError = 'Application deadline has passed';
    assert.equal(sanitizeErrorMessage(cleanError), 'Application deadline has passed');
});

test('Module 42 Frontend: Trust Badge Rendering strictly verifies authoritative evidence', () => {
    function renderTrustBadge(jobEvidence) {
        if (!jobEvidence || !jobEvidence.verificationStatus) {
            return { badge: 'UNVERIFIED', icon: 'shield-off', visible: false };
        }
        if (jobEvidence.verificationStatus === 'VERIFIED' && jobEvidence.verifiedBadgeAwarded === true) {
            return { badge: 'VERIFIED', icon: 'shield-check', visible: true, label: 'Verified Employer' };
        }
        if (jobEvidence.verificationStatus === 'PENDING_REVIEW') {
            return { badge: 'PENDING_REVIEW', icon: 'shield-clock', visible: false, label: 'Verification In Review' };
        }
        return { badge: 'UNVERIFIED', icon: 'shield-off', visible: false };
    }

    const verifiedResult = renderTrustBadge({
        verificationStatus: 'VERIFIED',
        verifiedBadgeAwarded: true
    });
    assert.equal(verifiedResult.visible, true);
    assert.equal(verifiedResult.badge, 'VERIFIED');
    assert.equal(verifiedResult.icon, 'shield-check');

    const pendingResult = renderTrustBadge({
        verificationStatus: 'PENDING_REVIEW',
        verifiedBadgeAwarded: false
    });
    assert.equal(pendingResult.visible, false);

    const forgedResult = renderTrustBadge({
        verificationStatus: 'UNVERIFIED',
        verifiedBadgeAwarded: true // inconsistent client data
    });
    assert.equal(forgedResult.visible, false);
});

test('Module 42 Frontend: Pagination and Sorting parameter bounds validation', () => {
    function sanitizePaginationParams(page, size, allowedSortFields, requestedSort) {
        const safePage = Math.max(0, parseInt(page, 10) || 0);
        let safeSize = Math.max(1, Math.min(100, parseInt(size, 10) || 20));
        let safeSort = 'createdAt,desc';
        if (requestedSort && allowedSortFields.includes(requestedSort)) {
            safeSort = requestedSort;
        }
        return { page: safePage, size: safeSize, sort: safeSort };
    }

    const allowed = ['createdAt,desc', 'appliedDate,desc', 'jobTitle,asc'];
    const malicious = sanitizePaginationParams(-5, 99999, allowed, 'creditBalance; DROP TABLE users;--');
    assert.equal(malicious.page, 0);
    assert.equal(malicious.size, 100);
    assert.equal(malicious.sort, 'createdAt,desc');

    const legitimate = sanitizePaginationParams(2, 25, allowed, 'appliedDate,desc');
    assert.equal(legitimate.page, 2);
    assert.equal(legitimate.size, 25);
    assert.equal(legitimate.sort, 'appliedDate,desc');
});

test('Module 42 Frontend: Recruiter response duration formatting and SLA display bounds', () => {
    function formatResponseCommitment(durationValue, durationUnit) {
        if (!durationValue || durationValue <= 0 || !durationUnit) {
            return null;
        }
        const unit = String(durationUnit).toLowerCase();
        const plural = durationValue === 1 ? '' : 's';
        if (unit === 'hours') return `Responds within ${durationValue} hour${plural}`;
        if (unit === 'days') return `Responds within ${durationValue} day${plural}`;
        if (unit === 'weeks') return `Responds within ${durationValue} week${plural}`;
        return `Responds within ${durationValue} ${unit}`;
    }

    assert.equal(formatResponseCommitment(3, 'DAYS'), 'Responds within 3 days');
    assert.equal(formatResponseCommitment(1, 'DAYS'), 'Responds within 1 day');
    assert.equal(formatResponseCommitment(24, 'HOURS'), 'Responds within 24 hours');
    assert.equal(formatResponseCommitment(0, 'DAYS'), null);
    assert.equal(formatResponseCommitment(-2, 'DAYS'), null);
});

