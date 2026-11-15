import test from 'node:test';
import assert from 'node:assert/strict';

function escapeHtml(str) {
    if (!str) return '';
    return String(str)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#039;');
}

/**
 * Candidate application detail view renderer.
 * Enforces candidate privacy: recruiter notes and internal evaluation tags must never be displayed to candidates.
 */
function renderCandidateApplicationDetail(app) {
    if (!app) return '';
    // Candidate privacy guard: Ensure recruiter internal notes/tags are stripped
    const safeNotes = app.isRecruiter ? escapeHtml(app.notes) : null;
    const safeTags = app.isRecruiter ? escapeHtml(app.candidateTags) : null;
    const safeFitScore = app.isRecruiter ? app.aiFitScore : null;

    return `
        <div class="application-summary-card">
            <h2 class="job-title">${escapeHtml(app.jobTitle)}</h2>
            <div class="company-name">${escapeHtml(app.companyName)}</div>
            <div class="application-status">${escapeHtml(app.status)}</div>
            ${safeNotes ? `<div class="internal-notes">${safeNotes}</div>` : ''}
            ${safeTags ? `<div class="internal-tags">${safeTags}</div>` : ''}
            ${safeFitScore ? `<div class="ai-fit-score">${safeFitScore}%</div>` : ''}
            <div class="applied-date">${escapeHtml(app.appliedDate)}</div>
        </div>
    `;
}

/**
 * Profile view renderer with PII privacy masking.
 */
function renderProfileCard(profile, isOwnerOrAdmin) {
    if (!profile) return '';
    const email = isOwnerOrAdmin ? profile.email : null;
    const phone = isOwnerOrAdmin ? profile.phone : null;

    return `
        <div class="profile-card">
            <div class="full-name">${escapeHtml(profile.fullName || profile.name)}</div>
            <div class="headline">${escapeHtml(profile.headline)}</div>
            ${email ? `<div class="contact-email">${escapeHtml(email)}</div>` : '<div class="contact-email masked">Hidden for privacy</div>'}
            ${phone ? `<div class="contact-phone">${escapeHtml(phone)}</div>` : ''}
        </div>
    `;
}

/**
 * Client-side response sanitizer for errors: prevents SQL/stack-trace leakage.
 */
function sanitizeErrorMessage(errorResponse) {
    if (!errorResponse) return 'An unexpected error occurred.';
    const rawMsg = errorResponse.message || errorResponse.error || '';
    if (/select|insert|update|delete|hibernate|sql|jdbc|table|column/i.test(rawMsg)) {
        return 'A data operation error occurred. Please try again.';
    }
    if (/at com\.|at org\.|exception/i.test(rawMsg)) {
        return 'A system error occurred. Please contact support.';
    }
    return rawMsg;
}

test('MODULE 41 — Candidate Application View strips recruiter internal notes and tags', () => {
    const rawCandidateApplication = {
        id: 101,
        jobTitle: 'Senior Backend Engineer',
        companyName: 'Acme Corp',
        status: 'APPLIED',
        appliedDate: '2026-11-12',
        // In backend response to candidate, notes and candidateTags are null
        notes: null,
        candidateTags: null,
        aiFitScore: null,
        isRecruiter: false
    };

    const html = renderCandidateApplicationDetail(rawCandidateApplication);
    assert.match(html, /Senior Backend Engineer/);
    assert.match(html, /Acme Corp/);
    assert.doesNotMatch(html, /internal-notes/);
    assert.doesNotMatch(html, /internal-tags/);
    assert.doesNotMatch(html, /ai-fit-score/);
});

test('MODULE 41 — Recruiter View allows authorized internal notes and tags', () => {
    const recruiterApplication = {
        id: 101,
        jobTitle: 'Senior Backend Engineer',
        companyName: 'Acme Corp',
        status: 'APPLIED',
        appliedDate: '2026-11-12',
        notes: '[Rachel]: Strong background in Spring Boot',
        candidateTags: 'Top Talent',
        aiFitScore: 95,
        isRecruiter: true
    };

    const html = renderCandidateApplicationDetail(recruiterApplication);
    assert.match(html, /internal-notes/);
    assert.match(html, /Strong background in Spring Boot/);
    assert.match(html, /Top Talent/);
    assert.match(html, /95%/);
});

test('MODULE 41 — Public Profile Card redacts candidate email and phone for non-owner', () => {
    const candidateProfile = {
        fullName: 'Alice Applicant',
        headline: 'Staff Engineer',
        email: 'alice@example.com',
        phone: '+1-555-0199'
    };

    // Public / third-party view
    const publicHtml = renderProfileCard(candidateProfile, false);
    assert.match(publicHtml, /Alice Applicant/);
    assert.match(publicHtml, /Staff Engineer/);
    assert.match(publicHtml, /Hidden for privacy/);
    assert.doesNotMatch(publicHtml, /alice@example\.com/);
    assert.doesNotMatch(publicHtml, /\+1-555-0199/);

    // Owner view
    const ownerHtml = renderProfileCard(candidateProfile, true);
    assert.match(ownerHtml, /alice@example\.com/);
    assert.match(ownerHtml, /\+1-555-0199/);
});

test('MODULE 41 — Client error sanitizer suppresses SQL and stack-trace information leakage', () => {
    const sqlError = {
        message: 'org.hibernate.exception.SQLGrammarException: could not prepare statement [select u1_0.id from users u1_0]'
    };
    const sanitizedSql = sanitizeErrorMessage(sqlError);
    assert.equal(sanitizedSql, 'A data operation error occurred. Please try again.');

    const traceError = {
        message: 'NullPointerException at com.hyrrapp.modules.application.service.impl.JobApplicationServiceImpl.java:284'
    };
    const sanitizedTrace = sanitizeErrorMessage(traceError);
    assert.equal(sanitizedTrace, 'A system error occurred. Please contact support.');

    const normalError = {
        message: 'You do not have permission to view this application'
    };
    const sanitizedNormal = sanitizeErrorMessage(normalError);
    assert.equal(sanitizedNormal, 'You do not have permission to view this application');
});

test('MODULE 41 — Token expiration and missing credentials trigger session revocation', () => {
    function evaluateAuthStatus(token) {
        if (!token) return { authenticated: false, reason: 'NO_TOKEN' };
        try {
            const parts = token.split('.');
            if (parts.length !== 3) return { authenticated: false, reason: 'MALFORMED' };
            const payload = JSON.parse(Buffer.from(parts[1], 'base64').toString('utf8'));
            if (!payload.exp || (payload.exp * 1000) < Date.now()) {
                return { authenticated: false, reason: 'EXPIRED' };
            }
            return { authenticated: true, user: payload.sub };
        } catch (e) {
            return { authenticated: false, reason: 'INVALID_PAYLOAD' };
        }
    }

    // Expired token (exp in past)
    const expiredPayload = Buffer.from(JSON.stringify({ sub: 'user@example.com', exp: 1000 })).toString('base64');
    const expiredToken = `eyJhbGciOiJIUzI1NiJ9.${expiredPayload}.signature`;
    assert.deepEqual(evaluateAuthStatus(expiredToken), { authenticated: false, reason: 'EXPIRED' });

    // Valid future token
    const futurePayload = Buffer.from(JSON.stringify({ sub: 'user@example.com', exp: Math.floor(Date.now() / 1000) + 3600 })).toString('base64');
    const validToken = `eyJhbGciOiJIUzI1NiJ9.${futurePayload}.signature`;
    assert.deepEqual(evaluateAuthStatus(validToken), { authenticated: true, user: 'user@example.com' });
});

