import { describe, it } from 'node:test';
import assert from 'node:assert/strict';

/**
 * MODULE 29: JOB AUTHENTICITY, RISK ASSESSMENT, FRAUD REPORTING & COMPLIANCE
 * Frontend report validation, category mapping, safe evidence sanitization,
 * deterministic risk level mapping, and moderation workflow unit tests.
 */

// Category mapping helper
function mapReasonToCategory(reason) {
    if (!reason) return 'OTHER_POLICY_VIOLATION';
    const r = String(reason).toLowerCase();
    if (r.includes('fee') || r.includes('deposit') || r.includes('money') || r.includes('pay') || r.includes('crypto')) {
        return 'FEE_OR_PAYMENT_REQUEST';
    }
    if (r.includes('impersonat') || r.includes('not the company') || r.includes('identity')) {
        return 'EMPLOYER_IMPERSONATION';
    }
    if (r.includes('scam') || r.includes('fraud') || r.includes('fake') || r.includes('suspicious')) {
        return 'SUSPECTED_FRAUD';
    }
    if (r.includes('whatsapp') || r.includes('telegram') || r.includes('contact')) {
        return 'SUSPICIOUS_CONTACT';
    }
    if (r.includes('salary') || r.includes('compensation') || r.includes('wage')) {
        return 'MISREPRESENTED_COMPENSATION';
    }
    if (r.includes('discriminat') || r.includes('gender') || r.includes('caste') || r.includes('age')) {
        return 'DISCRIMINATORY_CONTENT';
    }
    if (r.includes('phishing') || r.includes('external link') || r.includes('malware')) {
        return 'PHISHING_OR_EXTERNAL_LINK';
    }
    if (r.includes('misleading') || r.includes('inaccurate')) {
        return 'MISLEADING_DESCRIPTION';
    }
    return 'OTHER_POLICY_VIOLATION';
}

// Evidence URL safety validator
function isSafeEvidenceUrl(url) {
    if (!url) return true;
    const lower = String(url).toLowerCase().trim();
    if (lower.startsWith('javascript:') || lower.startsWith('data:') || lower.includes('<script')) {
        return false;
    }
    if (lower.endsWith('.exe') || lower.endsWith('.sh') || lower.endsWith('.bat') || lower.endsWith('.cmd')) {
        return false;
    }
    if (lower.includes('../') || lower.includes('..\\')) {
        return false;
    }
    return lower.startsWith('http://') || lower.startsWith('https://');
}

// Deterministic risk score to level mapper
function mapScoreToRiskLevel(score, forceReview = false) {
    const s = Math.max(0, Math.min(100, Math.round(Number(score) || 0)));
    let level = 'LOW';
    let requiresReview = forceReview;

    if (s >= 75) {
        level = 'CRITICAL';
        requiresReview = true;
    } else if (s >= 50) {
        level = 'HIGH';
        requiresReview = true;
    } else if (s >= 25) {
        level = 'MEDIUM';
    } else {
        level = 'LOW';
    }
    return { score: s, level, requiresReview };
}

// XSS text escaper for untrusted text
function escapeHtml(text) {
    if (!text) return '';
    return String(text)
        .replace(/&/g, '&amp;')
        .replace(/</g, '&lt;')
        .replace(/>/g, '&gt;')
        .replace(/"/g, '&quot;')
        .replace(/'/g, '&#39;');
}

describe('Module 29: Job Fraud Reporting & Category Mapping', () => {
    it('correctly categorizes fee and deposit requests', () => {
        assert.equal(mapReasonToCategory('Employer asks for an upfront registration fee'), 'FEE_OR_PAYMENT_REQUEST');
        assert.equal(mapReasonToCategory('Deposit required for equipment'), 'FEE_OR_PAYMENT_REQUEST');
        assert.equal(mapReasonToCategory('Demanded payment in cryptocurrency'), 'FEE_OR_PAYMENT_REQUEST');
    });

    it('correctly categorizes external contact bypasses', () => {
        assert.equal(mapReasonToCategory('Asked to message on whatsapp only'), 'SUSPICIOUS_CONTACT');
        assert.equal(mapReasonToCategory('Directs to anonymous telegram handle'), 'SUSPICIOUS_CONTACT');
    });

    it('correctly categorizes employer impersonation and phishing links', () => {
        assert.equal(mapReasonToCategory('Impersonating Acme Corp with fake logo'), 'EMPLOYER_IMPERSONATION');
        assert.equal(mapReasonToCategory('External phishing link stealing credentials'), 'PHISHING_OR_EXTERNAL_LINK');
    });

    it('falls back to OTHER_POLICY_VIOLATION on unrecognized input', () => {
        assert.equal(mapReasonToCategory('Miscellaneous concern'), 'OTHER_POLICY_VIOLATION');
        assert.equal(mapReasonToCategory(null), 'OTHER_POLICY_VIOLATION');
    });
});

describe('Module 29: Evidence Security & URL Validation', () => {
    it('allows valid HTTPS evidence URLs', () => {
        assert.equal(isSafeEvidenceUrl('https://storage.hyrrapp.com/evidence/screenshot.png'), true);
        assert.equal(isSafeEvidenceUrl('https://cloud.acme.com/docs/proof.pdf'), true);
        assert.equal(isSafeEvidenceUrl(''), true);
        assert.equal(isSafeEvidenceUrl(null), true);
    });

    it('rejects unsafe script, executable and path traversal URLs', () => {
        assert.equal(isSafeEvidenceUrl('javascript:alert(1)'), false);
        assert.equal(isSafeEvidenceUrl('https://badsite.com/malware.exe'), false);
        assert.equal(isSafeEvidenceUrl('https://badsite.com/run.sh'), false);
        assert.equal(isSafeEvidenceUrl('https://storage.hyrrapp.com/../../etc/passwd'), false);
    });
});

describe('Module 29: Deterministic Risk Scoring & Level Thresholds', () => {
    it('maps scores into correct deterministic risk tiers', () => {
        const low = mapScoreToRiskLevel(15);
        assert.equal(low.level, 'LOW');
        assert.equal(low.requiresReview, false);

        const med = mapScoreToRiskLevel(35);
        assert.equal(med.level, 'MEDIUM');
        assert.equal(med.requiresReview, false);

        const high = mapScoreToRiskLevel(60);
        assert.equal(high.level, 'HIGH');
        assert.equal(high.requiresReview, true);

        const crit = mapScoreToRiskLevel(85);
        assert.equal(crit.level, 'CRITICAL');
        assert.equal(crit.requiresReview, true);
    });

    it('respects forceReview flag regardless of numeric score', () => {
        const flagged = mapScoreToRiskLevel(20, true);
        assert.equal(flagged.requiresReview, true);
    });

    it('clamps numeric bounds strictly between 0 and 100', () => {
        assert.equal(mapScoreToRiskLevel(150).score, 100);
        assert.equal(mapScoreToRiskLevel(-20).score, 0);
    });
});

describe('Module 29: HTML Escaping & XSS Protection', () => {
    it('escapes dangerous HTML characters in user-provided report descriptions', () => {
        const malicious = '<script>alert("hack")</script>&"test"';
        const safe = escapeHtml(malicious);
        assert.equal(safe.includes('<script>'), false);
        assert.equal(safe, '&lt;script&gt;alert(&quot;hack&quot;)&lt;/script&gt;&amp;&quot;test&quot;');
    });
});
