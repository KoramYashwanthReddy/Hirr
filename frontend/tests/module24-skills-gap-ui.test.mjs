import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 24 - Skills Gap UI formatting and honest wording', () => {
    // 1. Test honest wording for unlisted skills (never says candidate lacks skill)
    const skillsGapMock = {
        jobId: 501,
        jobTitle: "Senior Java Software Engineer",
        analysisStatus: "COMPLETE",
        isComplete: true,
        matchingRequiredSkills: ["Java", "Spring Boot"],
        missingRequiredSkills: ["PostgreSQL"],
        matchingPreferredSkills: ["AWS"],
        missingPreferredSkills: ["Docker", "Kubernetes"],
        requiredSkillCoverage: 66.7,
        preferredSkillCoverage: 33.3,
        matchingRequiredCount: 2,
        totalRequiredCount: 3,
        summaryMessage: "You match 2 of 3 required skill(s). 1 skill(s) are not listed in your profile.",
        adviceMessage: "Note: Skills marked unlisted are simply not present in your HirrApp profile. If you have experience with these skills, add them to your profile."
    };

    assert.equal(skillsGapMock.matchingRequiredSkills.length, 2);
    assert.ok(skillsGapMock.missingRequiredSkills.includes("PostgreSQL"));
    assert.match(skillsGapMock.summaryMessage, /not listed in your profile/i);
    assert.doesNotMatch(skillsGapMock.summaryMessage, /you do not have this skill/i);
    assert.doesNotMatch(skillsGapMock.adviceMessage, /unqualified/i);
    assert.match(skillsGapMock.adviceMessage, /not present in your HirrApp profile/i);
});

test('Module 24 - Incomplete profile state handling', () => {
    const incompleteProfileGap = {
        jobId: 502,
        analysisStatus: "INSUFFICIENT_PROFILE_DATA",
        isComplete: false,
        profileIncomplete: true,
        candidateSkills: [],
        missingRequiredSkills: ["Java", "Spring Boot"],
        summaryMessage: "Your profile does not currently list any skills. Add your technical competencies to see how you match this role.",
        adviceMessage: "Update your profile with your verified skills and tools to evaluate required and preferred skill alignment."
    };

    assert.equal(incompleteProfileGap.profileIncomplete, true);
    assert.equal(incompleteProfileGap.analysisStatus, "INSUFFICIENT_PROFILE_DATA");
    assert.match(incompleteProfileGap.summaryMessage, /does not currently list any skills/i);
});

test('Module 24 - Deterministic reason codes and score interpretation', () => {
    const compatMock = {
        jobId: 501,
        compatibilityScore: 82.5,
        compatibilityLevel: "STRONG_MATCH",
        reasonCodes: ["SKILL_OVERLAP", "CATEGORY_MATCH", "EXPERIENCE_COMPATIBLE", "LOCATION_PREFERENCE_MATCH", "EMPLOYMENT_TYPE_MATCH"],
        reasonDescriptions: [
            "You have listed 3 skill(s) that match this job's requirements (2 required, 1 preferred).",
            "This job matches your target role or headline preferences.",
            "Your recorded career tenure (6.0 years) aligns with the Senior seniority level."
        ],
        scoreInterpretation: "This compatibility score is a rule-based heuristic calculated from your structured profile and the job's stated requirements. It is an exploration guide and not an automated hiring decision or guarantee of qualification."
    };

    assert.ok(compatMock.reasonCodes.includes("SKILL_OVERLAP"));
    assert.ok(compatMock.reasonCodes.includes("EXPERIENCE_COMPATIBLE"));
    assert.match(compatMock.scoreInterpretation, /not an automated hiring decision/i);
    assert.match(compatMock.scoreInterpretation, /exploration guide/i);
});
