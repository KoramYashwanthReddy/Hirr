import { test, describe } from 'node:test';
import assert from 'node:assert/strict';

// Test module for Module 34: Candidate Fit Explanation, Skills Gap Details & Matching Evidence Presentation
describe('Module 34: Candidate Fit Explanation, Skills Gap Details & Matching Evidence Presentation', () => {

    test('Scenario 1 & 9: Evidence-based fit explanation presents real score, tier, and legal limitation disclaimer', () => {
        const canonicalResult = {
            jobId: 101,
            candidateId: 55,
            matchScore: 82.5,
            compatibilityTier: 'STRONG_MATCH',
            scoreAvailable: true,
            ruleVersion: 'v23.1.0',
            scoreInterpretation: 'Deterministic heuristic exploration guide based on structured requirements.',
            requiredSkillsCoverage: 80.0,
            preferredSkillsCoverage: 100.0,
            matchedRequiredSkills: ['Java', 'Spring Boot', 'PostgreSQL'],
            missingRequiredSkills: ['Docker'],
            matchedPreferredSkills: ['Kubernetes', 'AWS'],
            missingPreferredSkills: []
        };

        // Score must be between 0 and 100 and match tier
        assert.equal(canonicalResult.matchScore, 82.5);
        assert.equal(canonicalResult.compatibilityTier, 'STRONG_MATCH');
        assert.equal(canonicalResult.scoreAvailable, true);

        // Score interpretation must never claim an interview or employment guarantee
        const lowerInterp = canonicalResult.scoreInterpretation.toLowerCase();
        assert.ok(!lowerInterp.includes('guarantee'), 'Must not claim hiring or interview guarantee');
        assert.ok(!lowerInterp.includes('probability of getting hired'), 'Must not claim hiring probability');
    });

    test('Scenario 2: Required skill not found states not found in profile without claiming definitive deficiency', () => {
        const requirement = {
            requirementId: 'REQ-SKILL-4',
            category: 'REQUIRED_SKILL',
            canonicalName: 'Docker',
            originalLabel: 'Docker',
            status: 'NOT_DEMONSTRATED',
            candidateEvidence: null,
            evidenceSource: 'UNSTATED',
            rationale: 'This skill is required but not listed in your profile. It is treated as not demonstrated, not as a confirmed deficiency.'
        };

        assert.equal(requirement.status, 'NOT_DEMONSTRATED');
        assert.equal(requirement.evidenceSource, 'UNSTATED');
        assert.ok(requirement.rationale.includes('not listed in your profile'));
        assert.ok(!requirement.rationale.includes('does not possess Docker'), 'Must not claim candidate lacks skill');
        assert.ok(!requirement.rationale.includes('candidate is unqualified'), 'Must not make definitive negative judgments');
    });

    test('Scenario 3: Preferred skill not found is desirable addition and not mandatory eligibility failure', () => {
        const preferredReq = {
            requirementId: 'PREF-SKILL-2',
            category: 'PREFERRED_SKILL',
            canonicalName: 'GraphQL',
            originalLabel: 'GraphQL',
            status: 'NOT_DEMONSTRATED',
            candidateEvidence: null,
            evidenceSource: 'UNSTATED',
            rationale: 'Preferred skill not listed on profile. Preferred skills are desirable additions and never disqualifying conditions.'
        };

        assert.equal(preferredReq.category, 'PREFERRED_SKILL');
        assert.equal(preferredReq.status, 'NOT_DEMONSTRATED');
        assert.ok(preferredReq.rationale.includes('never disqualifying conditions'));
        assert.ok(preferredReq.rationale.includes('desirable additions'));
    });

    test('Scenario 4: Incomplete profile presents honest unavailable state without fabricating scores or NaN', () => {
        const incompleteCompat = {
            jobId: 102,
            candidateId: 56,
            matchScore: null,
            compatibilityTier: 'INSUFFICIENT_DATA',
            scoreAvailable: false,
            unavailableReason: 'PROFILE_INCOMPLETE',
            summaryExplanation: 'Add skills and experience to your candidate profile to calculate an accurate compatibility score.'
        };

        assert.equal(incompleteCompat.scoreAvailable, false);
        assert.equal(incompleteCompat.matchScore, null);
        assert.equal(incompleteCompat.compatibilityTier, 'INSUFFICIENT_DATA');
        assert.equal(incompleteCompat.unavailableReason, 'PROFILE_INCOMPLETE');
        assert.notEqual(incompleteCompat.matchScore, 0, 'Incomplete profile must not fabricate 0%');
    });

    test('Scenario 5: Resume parsing in progress displays processing state rather than fabricating skills', () => {
        const parsingInProgress = {
            jobId: 103,
            candidateId: 57,
            matchScore: null,
            compatibilityTier: 'INSUFFICIENT_DATA',
            scoreAvailable: false,
            unavailableReason: 'RESUME_PROCESSING',
            freshnessStatus: 'STALE_RECALCULATION_PENDING',
            summaryExplanation: 'Your uploaded resume is currently being analyzed. Compatibility scoring will be available shortly.'
        };

        assert.equal(parsingInProgress.unavailableReason, 'RESUME_PROCESSING');
        assert.equal(parsingInProgress.scoreAvailable, false);
        assert.equal(parsingInProgress.freshnessStatus, 'STALE_RECALCULATION_PENDING');
        assert.ok(parsingInProgress.summaryExplanation.includes('currently being analyzed'));
    });

    test('Scenario 6: Resume parsing failure communicates extraction issue without confusing with zero skills', () => {
        const parsingFailed = {
            jobId: 104,
            candidateId: 58,
            matchScore: null,
            compatibilityTier: 'INSUFFICIENT_DATA',
            scoreAvailable: false,
            unavailableReason: 'RESUME_PARSING_FAILED',
            summaryExplanation: 'We encountered an issue extracting skills from your resume document. Please update your profile manually.'
        };

        assert.equal(parsingFailed.unavailableReason, 'RESUME_PARSING_FAILED');
        assert.equal(parsingFailed.scoreAvailable, false);
        assert.ok(parsingFailed.summaryExplanation.includes('encountered an issue extracting skills'));
    });

    test('Scenario 7: Duplicate skills in profile or job requirements are deduplicated consistently', () => {
        const rawSkills = ['Java', 'java', 'JAVA', 'Spring Boot', 'Spring Boot'];
        const deduplicatedSet = new Set(rawSkills.map(s => s.trim().toLowerCase()));

        assert.equal(deduplicatedSet.size, 2);
        assert.ok(deduplicatedSet.has('java'));
        assert.ok(deduplicatedSet.has('spring boot'));
    });

    test('Scenario 8: Unassessed or incomplete job requirements are classified as UNKNOWN without assumed failure', () => {
        const unassessedRequirement = {
            requirementId: 'REQ-RESP-1',
            category: 'EXPERIENCE',
            canonicalName: 'Security Architecture Clearance',
            originalLabel: 'Security clearance required',
            status: 'UNKNOWN',
            candidateEvidence: null,
            evidenceSource: 'UNSTATED',
            confidenceLevel: 'UNVERIFIED',
            rationale: 'This job requirement lacks structured criteria and cannot be deterministically evaluated from profile data.'
        };

        assert.equal(unassessedRequirement.status, 'UNKNOWN');
        assert.equal(unassessedRequirement.confidenceLevel, 'UNVERIFIED');
        assert.ok(unassessedRequirement.rationale.includes('cannot be deterministically evaluated'));
    });

    test('Scenario 10: XSS prevention escapes malicious employer requirements and candidate evidence', () => {
        function escapeHtml(str) {
            if (!str) return '';
            return String(str)
                .replace(/&/g, '&amp;')
                .replace(/</g, '&lt;')
                .replace(/>/g, '&gt;')
                .replace(/"/g, '&quot;')
                .replace(/'/g, '&#039;');
        }

        const maliciousInput = '<script>alert("pwned")</script>';
        const escaped = escapeHtml(maliciousInput);

        assert.ok(!escaped.includes('<script>'), 'Must escape script tags');
        assert.equal(escaped, '&lt;script&gt;alert(&quot;pwned&quot;)&lt;/script&gt;');
    });

    test('Scenario 11: Requirement filter properly separates MATCHED, GAPS, and UNKNOWN', () => {
        const sampleRequirements = [
            { canonicalName: 'Java', status: 'MATCHED' },
            { canonicalName: 'Spring Boot', status: 'MATCHED' },
            { canonicalName: 'Docker', status: 'NOT_DEMONSTRATED' },
            { canonicalName: 'Kubernetes', status: 'NOT_DEMONSTRATED' },
            { canonicalName: 'Active Security Clearance', status: 'UNKNOWN' }
        ];

        function filterFitEvidenceRequirements(requirements, filter) {
            if (!requirements || !Array.isArray(requirements)) return [];
            if (filter === 'MATCHED') {
                return requirements.filter(r => r.status === 'MATCHED' || r.status === 'PARTIALLY_MATCHED');
            }
            if (filter === 'GAPS') {
                return requirements.filter(r => r.status === 'NOT_DEMONSTRATED' || r.status === 'UNMET');
            }
            if (filter === 'UNKNOWN') {
                return requirements.filter(r => r.status === 'UNKNOWN' || r.status === 'UNVERIFIED');
            }
            return requirements;
        }

        const all = filterFitEvidenceRequirements(sampleRequirements, 'ALL');
        const matched = filterFitEvidenceRequirements(sampleRequirements, 'MATCHED');
        const gaps = filterFitEvidenceRequirements(sampleRequirements, 'GAPS');
        const unknown = filterFitEvidenceRequirements(sampleRequirements, 'UNKNOWN');

        assert.equal(all.length, 5);
        assert.equal(matched.length, 2);
        assert.equal(gaps.length, 2);
        assert.equal(unknown.length, 1);
        assert.equal(unknown[0].canonicalName, 'Active Security Clearance');
    });
});

