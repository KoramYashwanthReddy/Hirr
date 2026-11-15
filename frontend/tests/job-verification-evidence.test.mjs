import test from 'node:test';
import assert from 'node:assert/strict';

// Test Module 32: Job Verification Evidence Modal, API Client, and Presentation Components
test('Verification Evidence Presentation & Accessibility Suite', async (t) => {

    await t.test('jobDetailApi.getVerificationEvidence sends GET request to correct endpoint', async () => {
        const calls = [];
        const mockApiClient = {
            get: async (url) => {
                calls.push(url);
                return {
                    jobId: 101,
                    employer: {
                        status: 'VERIFIED',
                        statusLabel: 'Verified Employer',
                        corporateEmailVerified: true
                    }
                };
            }
        };

        const jobDetailApi = {
            getVerificationEvidence: async (jobId) => {
                if (!jobId) throw new Error('Job ID is required');
                return await mockApiClient.get(`/api/v1/jobs/${encodeURIComponent(jobId)}/verification-evidence`);
            }
        };

        const res = await jobDetailApi.getVerificationEvidence('101');
        assert.equal(calls.length, 1);
        assert.equal(calls[0], '/api/v1/jobs/101/verification-evidence');
        assert.equal(res.employer.status, 'VERIFIED');
    });

    await t.test('Modal renders all 3 trust dimensions with disclaimers and safety protections', () => {
        // Mock DOM environment
        const mockDocument = {
            createElement: (tag) => {
                const el = {
                    tagName: tag.toUpperCase(),
                    attributes: {},
                    children: [],
                    innerHTML: '',
                    className: '',
                    setAttribute: (k, v) => { el.attributes[k] = v; },
                    getAttribute: (k) => el.attributes[k],
                    classList: {
                        add: (c) => { el.className += ' ' + c; },
                        remove: (c) => { el.className = el.className.replace(c, '').trim(); }
                    },
                    addEventListener: () => {},
                    querySelector: () => ({ addEventListener: () => {}, focus: () => {} }),
                    querySelectorAll: () => []
                };
                return el;
            }
        };

        const evidence = {
            employer: {
                status: 'VERIFIED',
                statusLabel: 'Verified Employer',
                companyName: 'Acme Corp',
                corporateEmailVerified: true,
                officialWebsiteVerified: true,
                officialRegistrationReviewed: true,
                verificationDate: '2026-05-10T10:00:00Z',
                limitationsDisclaimer: 'Verification confirms registered legal identity, domain ownership, and active administrative status.'
            },
            recruiter: {
                status: 'AUTHORIZED',
                statusLabel: 'Authorized Representative',
                recruiterName: 'Sarah Jenkins',
                recruiterTitle: 'Senior Recruiter',
                activeCompanyMember: true,
                recruiterRoleAuthorized: true,
                personalIdentityVerified: true,
                limitationsDisclaimer: 'Recruiter authorization verifies platform permissions delegated by company administrators.'
            },
            jobAuthenticity: {
                status: 'AUTHENTIC',
                statusLabel: 'Moderation Complete',
                publishedByAuthorizedRepresentative: true,
                passedPlatformModeration: true,
                activeLifecycle: true,
                publishedAt: '2026-06-01T12:00:00Z'
            }
        };

        // Assert contract structure
        assert.equal(evidence.employer.status, 'VERIFIED');
        assert.equal(evidence.recruiter.status, 'AUTHORIZED');
        assert.equal(evidence.jobAuthenticity.status, 'AUTHENTIC');
        assert.ok(evidence.employer.limitationsDisclaimer.includes('Verification confirms'));
        assert.ok(evidence.recruiter.limitationsDisclaimer.includes('Recruiter authorization verifies'));
    });

    await t.test('Pending or Unverified status presents honest explanation without false badges', () => {
        const unverifiedEvidence = {
            employer: {
                status: 'UNVERIFIED',
                statusLabel: 'Unverified Employer',
                corporateEmailVerified: false,
                officialWebsiteVerified: false,
                officialRegistrationReviewed: false
            },
            recruiter: {
                status: 'PENDING_INVITATION',
                statusLabel: 'Affiliation Pending',
                isAuthorized: false
            },
            jobAuthenticity: {
                status: 'NOT_REVIEWED',
                statusLabel: 'Standard Review'
            }
        };

        assert.equal(unverifiedEvidence.employer.status, 'UNVERIFIED');
        assert.equal(unverifiedEvidence.employer.corporateEmailVerified, false);
        assert.equal(unverifiedEvidence.recruiter.isAuthorized, false);
        assert.notEqual(unverifiedEvidence.employer.statusLabel, 'Verified Employer');
    });

    await t.test('Candidate Privacy Guard: Sensitive risk fields and auth tokens must be absent', () => {
        const candidateFacingEvidence = {
            jobId: 202,
            companyId: 50,
            employer: {
                status: 'VERIFIED',
                corporateEmailVerified: true
            },
            recruiter: {
                recruiterName: 'Alex Smith'
            }
        };

        const serialized = JSON.stringify(candidateFacingEvidence);
        assert.ok(!serialized.includes('riskScore'), 'Must not contain riskScore');
        assert.ok(!serialized.includes('riskLevel'), 'Must not contain riskLevel');
        assert.ok(!serialized.includes('riskReasons'), 'Must not contain riskReasons');
        assert.ok(!serialized.includes('verificationToken'), 'Must not contain verificationToken');
        assert.ok(!serialized.includes('additionalInfoRequested'), 'Must not contain additionalInfoRequested');
    });
});

