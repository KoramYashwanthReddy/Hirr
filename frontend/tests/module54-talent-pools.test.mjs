import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 54 - Talent pool filtering by keyword and category', () => {
    const pools = [
        { id: 1, name: 'Senior Backend Engineers', category: 'ENGINEERING', description: 'Java and Go experts' },
        { id: 2, name: 'Lead UI/UX Designers', category: 'DESIGN', description: 'Design systems and mobile UX' },
        { id: 3, name: 'Silver Medalists Q3', category: 'SILVER_MEDALISTS', description: 'Final round candidates for future requisitions' }
    ];

    function filterPools(items, query, cat) {
        const q = (query || '').toLowerCase().trim();
        return items.filter(p => {
            const matchesQuery = !q || p.name.toLowerCase().includes(q) || (p.description && p.description.toLowerCase().includes(q));
            const matchesCat = !cat || p.category === cat;
            return matchesQuery && matchesCat;
        });
    }

    assert.equal(filterPools(pools, 'backend', '').length, 1);
    assert.equal(filterPools(pools, 'backend', '')[0].id, 1);
    assert.equal(filterPools(pools, '', 'DESIGN').length, 1);
    assert.equal(filterPools(pools, 'future', 'SILVER_MEDALISTS').length, 1);
    assert.equal(filterPools(pools, 'nonexistent', '').length, 0);
});

test('Module 54 - Candidate eligibility evaluation for rediscovery and pool addition', () => {
    function evaluateEligibility({ hasAppliedToCompany, visibilityMode, recruiterSignal }) {
        if (hasAppliedToCompany) {
            return { eligible: true, reason: 'PAST_APPLICANT' };
        }
        if (visibilityMode !== 'PRIVATE' && recruiterSignal === true) {
            return { eligible: true, reason: 'OPEN_RECRUITER_SIGNAL' };
        }
        return { eligible: false, reason: 'PRIVACY_RESTRICTED' };
    }

    // Past applicant with private profile: eligible because of prior relationship with this company
    const pastApp = evaluateEligibility({ hasAppliedToCompany: true, visibilityMode: 'PRIVATE', recruiterSignal: false });
    assert.equal(pastApp.eligible, true);
    assert.equal(pastApp.reason, 'PAST_APPLICANT');

    // Public profile with active recruiter signal: eligible
    const openSignal = evaluateEligibility({ hasAppliedToCompany: false, visibilityMode: 'PUBLIC', recruiterSignal: true });
    assert.equal(openSignal.eligible, true);
    assert.equal(openSignal.reason, 'OPEN_RECRUITER_SIGNAL');

    // Private profile without prior application: NOT eligible
    const privateProfile = evaluateEligibility({ hasAppliedToCompany: false, visibilityMode: 'PRIVATE', recruiterSignal: true });
    assert.equal(privateProfile.eligible, false);
    assert.equal(privateProfile.reason, 'PRIVACY_RESTRICTED');

    // Recruiter signal off: NOT eligible
    const signalOff = evaluateEligibility({ hasAppliedToCompany: false, visibilityMode: 'PUBLIC', recruiterSignal: false });
    assert.equal(signalOff.eligible, false);
});

test('Module 54 - Contact info and resume privacy masking', () => {
    function maskContactInfo(user, privacy, hasPastApplication) {
        const showEmail = hasPastApplication || (privacy && privacy.showEmail);
        const showPhone = hasPastApplication || (privacy && privacy.showPhone);
        const showResumes = hasPastApplication || (privacy && privacy.showResumes);

        let email = 'Masked';
        if (showEmail && user.email) {
            email = user.email;
        } else if (user.email && user.email.includes('@')) {
            const at = user.email.indexOf('@');
            email = user.email[0] + '***' + user.email.substring(at);
        }

        let phone = showPhone ? (user.phone || 'None') : 'Masked';
        let resumeUrl = showResumes ? user.resumeUrl : null;

        return {
            email,
            phone,
            hasResume: showResumes && !!user.resumeUrl,
            resumeUrl,
            isContactMasked: !showEmail,
            isResumeMasked: !showResumes
        };
    }

    const testUser = { email: 'developer@example.com', phone: '+1234567890', resumeUrl: 's3://resumes/dev.pdf' };

    // Discovered via recruiter signal with privacy restricted contact
    const masked = maskContactInfo(testUser, { showEmail: false, showPhone: false, showResumes: false }, false);
    assert.equal(masked.email, 'd***@example.com');
    assert.equal(masked.phone, 'Masked');
    assert.equal(masked.hasResume, false);
    assert.equal(masked.resumeUrl, null);
    assert.equal(masked.isContactMasked, true);

    // Prior company applicant: unmasked
    const applicant = maskContactInfo(testUser, { showEmail: false, showPhone: false, showResumes: false }, true);
    assert.equal(applicant.email, 'developer@example.com');
    assert.equal(applicant.phone, '+1234567890');
    assert.equal(applicant.hasResume, true);
    assert.equal(applicant.resumeUrl, 's3://resumes/dev.pdf');
    assert.equal(applicant.isContactMasked, false);
});

test('Module 54 - Deterministic cohort search criteria filtering (No-AI)', () => {
    const candidates = [
        { id: 1, name: 'Alice Smith', skills: ['Java', 'Spring Boot', 'PostgreSQL'], exp: 8, company: 'TechCorp', status: 'REJECTED' },
        { id: 2, name: 'Bob Jones', skills: ['React', 'TypeScript', 'Node.js'], exp: 4, company: 'StartupX', status: 'OFFER_DECLINED' },
        { id: 3, name: 'Carol White', skills: ['Java', 'Kubernetes', 'AWS'], exp: 6, company: 'CloudSys', status: 'APPLIED' }
    ];

    function matchCohort(candidate, criteria) {
        if (criteria.skills && criteria.skills.length > 0) {
            const candLower = candidate.skills.map(s => s.toLowerCase());
            for (const s of criteria.skills) {
                if (!candLower.includes(s.toLowerCase())) return false;
            }
        }
        if (criteria.minExp !== undefined && candidate.exp < criteria.minExp) {
            return false;
        }
        if (criteria.status && criteria.status !== 'ANY' && candidate.status !== criteria.status) {
            return false;
        }
        return true;
    }

    // Filter 1: Java skills and >= 5 years experience
    const javaSeniors = candidates.filter(c => matchCohort(c, { skills: ['Java'], minExp: 5 }));
    assert.equal(javaSeniors.length, 2);
    assert.deepEqual(javaSeniors.map(c => c.id), [1, 3]);

    // Filter 2: Silver medalists (past status REJECTED) with Java
    const silverMedalists = candidates.filter(c => matchCohort(c, { skills: ['Java'], status: 'REJECTED' }));
    assert.equal(silverMedalists.length, 1);
    assert.equal(silverMedalists[0].id, 1);

    // Filter 3: Non-matching skills
    const pythonDevs = candidates.filter(c => matchCohort(c, { skills: ['Python'] }));
    assert.equal(pythonDevs.length, 0);
});

test('Module 54 - HTML entity escaping for XSS prevention in candidate notes and tags', () => {
    function escapeHtml(str) {
        if (!str) return '';
        return String(str)
            .replace(/&/g, '&amp;')
            .replace(/</g, '&lt;')
            .replace(/>/g, '&gt;')
            .replace(/"/g, '&quot;')
            .replace(/'/g, '&#039;');
    }

    const payload = '<script>alert("xss")</script>';
    const escaped = escapeHtml(payload);
    assert.equal(escaped, '&lt;script&gt;alert(&quot;xss&quot;)&lt;/script&gt;');
    assert.equal(escaped.includes('<script>'), false);

    const safeTag = escapeHtml('backend-lead & architect');
    assert.equal(safeTag, 'backend-lead &amp; architect');
});

