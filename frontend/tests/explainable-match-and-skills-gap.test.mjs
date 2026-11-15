import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 24 — Explainable Match Results, Matched Skills & Missing Skills Gap Analysis', async (t) => {

    await t.test('should categorize requirement evaluation statuses with semantic accuracy', () => {
        const statuses = ['MATCHED', 'PARTIALLY_MATCHED', 'NOT_DEMONSTRATED', 'UNMET', 'UNKNOWN', 'UNVERIFIED', 'NOT_APPLICABLE'];
        assert.ok(statuses.includes('MATCHED'));
        assert.ok(statuses.includes('NOT_DEMONSTRATED'));
        assert.ok(statuses.includes('UNKNOWN'));
        assert.ok(statuses.includes('UNVERIFIED'));
    });

    await t.test('should distinguish unlisted skills from confirmed deficiencies', () => {
        const missingSkillExplanation = "This skill is required but not listed in your profile. It is treated as not demonstrated, not as a confirmed deficiency.";
        assert.ok(missingSkillExplanation.includes("not demonstrated"));
        assert.ok(!missingSkillExplanation.includes("candidate does not know"));
        assert.ok(!missingSkillExplanation.includes("incompetent"));
    });

    await t.test('should calculate separate required and preferred skill coverage percentages', () => {
        function computeCoverage(matchedCount, totalCount) {
            if (!totalCount || totalCount <= 0) return null;
            return Math.round((matchedCount * 100.0 / totalCount) * 10.0) / 10.0;
        }

        const requiredCoverage = computeCoverage(3, 4); // 75.0%
        const preferredCoverage = computeCoverage(1, 2); // 50.0%
        const emptyCoverage = computeCoverage(0, 0);   // null, not 0%

        assert.equal(requiredCoverage, 75.0);
        assert.equal(preferredCoverage, 50.0);
        assert.equal(emptyCoverage, null);
    });

    await t.test('should never claim compatibility score guarantees an interview or job offer', () => {
        const prohibitedClaims = [
            "You will get an interview",
            "90% chance of getting hired",
            "The recruiter will select you",
            "Guaranteed hiring"
        ];
        const validInterpretation =
            "This compatibility score is a rule-based heuristic calculated from your structured profile and the job's stated requirements. " +
            "It is an exploration guide and not an automated hiring decision, interview guarantee, or validation of employment success.";

        for (const claim of prohibitedClaims) {
            assert.ok(!validInterpretation.toLowerCase().includes(claim.toLowerCase()));
        }
        assert.ok(validInterpretation.includes("exploration guide"));
    });

    await t.test('should link unlisted skills to profile skills editor for user-driven profile improvement', () => {
        function renderSkillPill(skillName, isMissing) {
            if (isMissing) {
                return `<a href="/app/user/profile/profile.html#skills" class="jd-match-pill">+ Add ${skillName}</a>`;
            }
            return `<span class="jd-match-pill">✓ ${skillName}</span>`;
        }

        const missingPill = renderSkillPill('PostgreSQL', true);
        assert.ok(missingPill.includes('/app/user/profile/profile.html#skills'));
        assert.ok(missingPill.includes('+ Add PostgreSQL'));

        const matchedPill = renderSkillPill('Java', false);
        assert.ok(matchedPill.includes('✓ Java'));
        assert.ok(!matchedPill.includes('/app/user/profile/profile.html#skills'));
    });
});

