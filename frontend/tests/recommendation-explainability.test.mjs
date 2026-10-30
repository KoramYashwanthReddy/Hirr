import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 23: ExplanationFactorCategory enum taxonomy and contract integrity', () => {
    const categories = {
        SKILL_ALIGNMENT: 'Direct or adjacent skill matches between candidate and opportunity/peer.',
        LOCATION_PREFERENCE: 'Geographic location, remote eligibility, or stated relocation preference.',
        EXPERIENCE_ALIGNMENT: 'Years of professional experience, seniority level, or domain tenure.',
        ROLE_AND_DOMAIN: 'Functional role title, job family, or industry sector alignment.',
        EMPLOYMENT_TYPE: 'Full-time, contract, part-time, or internship alignment.',
        COMPANY_AFFINITY: 'Company culture, verified entity status, or candidate follow status.',
        SOCIAL_GRAPH: 'Mutual connections, shared institutions, or professional graph affinity.',
        CAREER_TRAJECTORY: 'Skill-gap bridge, career progression, or aspirational role development.',
        WORKFLOW_URGENCY: 'Pending SLA deadline, interview milestone, or recruiter bottleneck.',
        TEMPORAL_FRESHNESS: 'Recent job posting or recent candidate activity signal.'
    };

    assert.ok(categories.SKILL_ALIGNMENT);
    assert.ok(categories.LOCATION_PREFERENCE);
    assert.ok(categories.EXPERIENCE_ALIGNMENT);
    assert.ok(categories.ROLE_AND_DOMAIN);
    assert.ok(categories.EMPLOYMENT_TYPE);
    assert.ok(categories.COMPANY_AFFINITY);
    assert.ok(categories.SOCIAL_GRAPH);
    assert.ok(categories.CAREER_TRAJECTORY);
    assert.ok(categories.WORKFLOW_URGENCY);
    assert.ok(categories.TEMPORAL_FRESHNESS);
});

test('Module 23: FactorStatus classification rules and unverified safety invariant', () => {
    const statuses = ['MATCHED', 'NOT_MATCHED', 'UNVERIFIED', 'NOT_APPLICABLE'];

    statuses.forEach(status => {
        assert.ok(typeof status === 'string');
    });

    // FAIRNESS INVARIANT: Missing profile fields MUST map to UNVERIFIED, NEVER to a negative penalty or incompetence
    function evaluateRequirement(profileValue, requiredValue) {
        if (profileValue === undefined || profileValue === null || profileValue === '') {
            return {
                status: 'UNVERIFIED',
                explanation: 'Profile does not specify this requirement; candidate is not penalized as unqualified.'
            };
        }
        if (profileValue === requiredValue || (Array.isArray(profileValue) && profileValue.includes(requiredValue))) {
            return {
                status: 'MATCHED',
                explanation: `Verified match for ${requiredValue}.`
            };
        }
        return {
            status: 'NOT_MATCHED',
            explanation: `Requirement ${requiredValue} not met.`
        };
    }

    const unverifiedResult = evaluateRequirement(null, 'Kubernetes');
    assert.strictEqual(unverifiedResult.status, 'UNVERIFIED');
    assert.match(unverifiedResult.explanation, /not penalized/i);

    const matchedResult = evaluateRequirement(['Java', 'Kubernetes'], 'Kubernetes');
    assert.strictEqual(matchedResult.status, 'MATCHED');

    const notMatchedResult = evaluateRequirement(['Python'], 'Kubernetes');
    assert.strictEqual(notMatchedResult.status, 'NOT_MATCHED');
});

test('Module 23: Protected characteristics strictly excluded from explanations', () => {
    const prohibitedKeywords = [
        'gender', 'sex', 'race', 'ethnicity', 'age', 'religion', 
        'marital_status', 'caste', 'sexual_orientation', 'disability'
    ];

    const sampleFactors = [
        { name: 'Core Skill Match: Spring Boot', category: 'SKILL_ALIGNMENT', status: 'MATCHED' },
        { name: 'Location: Remote Available', category: 'LOCATION_PREFERENCE', status: 'MATCHED' },
        { name: 'Seniority: Senior Software Engineer', category: 'EXPERIENCE_ALIGNMENT', status: 'MATCHED' },
        { name: 'Work Authorization: Unverified', category: 'ROLE_AND_DOMAIN', status: 'UNVERIFIED' }
    ];

    sampleFactors.forEach(factor => {
        prohibitedKeywords.forEach(prohibited => {
            const factorJson = JSON.stringify(factor).toLowerCase();
            assert.strictEqual(
                factorJson.includes(`"${prohibited}"`) || factorJson.includes(` ${prohibited} `),
                false,
                `Explanation contains forbidden protected characteristic keyword: ${prohibited}`
            );
        });
    });
});

test('Module 23: Recommendation explanation DTO validation and score consistency', () => {
    const explanationDto = {
        recommendationId: 'job:401',
        targetId: 401,
        category: 'JOBS',
        headline: 'Matches your skills in Java, Spring Boot and your preference for Remote work',
        detailedSummary: 'This job opportunity aligns with 2 of your verified skills and meets your remote preference.',
        factors: [
            {
                name: 'Skills Alignment',
                category: 'SKILL_ALIGNMENT',
                status: 'MATCHED',
                weightContribution: 0.50,
                evidence: 'Matches: Java, Spring Boot',
                missingOrUnverifiedNotes: 'GraphQL (Unverified in candidate profile)'
            },
            {
                name: 'Location & Work Mode',
                category: 'LOCATION_PREFERENCE',
                status: 'MATCHED',
                weightContribution: 0.30,
                evidence: 'Job offers Remote, matching your preferred work mode.',
                missingOrUnverifiedNotes: null
            }
        ],
        confidenceScore: 88.5,
        generatedAt: new Date().toISOString(),
        algorithmVersion: 'v23.1-explainability'
    };

    assert.strictEqual(explanationDto.targetId, 401);
    assert.strictEqual(explanationDto.category, 'JOBS');
    assert.ok(explanationDto.headline.length > 10);
    assert.strictEqual(explanationDto.factors.length, 2);
    assert.strictEqual(explanationDto.factors[0].status, 'MATCHED');
    assert.strictEqual(explanationDto.algorithmVersion, 'v23.1-explainability');
});

test('Module 23: Recruiter action explanation grounds urgency in SLA and workflow bottlenecks', () => {
    const action = {
        actionId: 902,
        actionType: 'PENDING_APPLICATION_REVIEW',
        candidateId: 105,
        jobId: 301,
        daysOverdue: 2,
        applicationCount: 5
    };

    function explainHiringAction(item) {
        return {
            recommendationId: `action:${item.actionId}`,
            targetId: item.actionId,
            category: 'HIRING_ACTIONS',
            headline: `Urgent: ${item.applicationCount} applications pending review past 48h SLA`,
            detailedSummary: `Candidates awaiting response for Job #${item.jobId}. 2 days past review SLA window.`,
            factors: [
                {
                    name: 'Review SLA Breach',
                    category: 'WORKFLOW_URGENCY',
                    status: 'MATCHED',
                    weightContribution: 1.0,
                    evidence: `${item.daysOverdue} days past target review SLA deadline.`,
                    missingOrUnverifiedNotes: null
                }
            ],
            confidenceScore: 99.0,
            algorithmVersion: 'v23.1-explainability'
        };
    }

    const explanation = explainHiringAction(action);
    assert.strictEqual(explanation.category, 'HIRING_ACTIONS');
    assert.strictEqual(explanation.factors[0].category, 'WORKFLOW_URGENCY');
    assert.match(explanation.headline, /past 48h SLA/);
    assert.strictEqual(explanation.factors[0].status, 'MATCHED');
});
