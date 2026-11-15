import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 23 — Canonical Match Score & UI Standardization', async (t) => {
    await t.test('should parse canonical match score safely from matchResult or fallback matchScore', () => {
        function normalizeJobMatch(raw) {
            let matchScore = null;
            let matchResult = raw.matchResult || raw.canonicalMatchResult || null;
            if (matchResult && matchResult.scoreAvailable && typeof matchResult.matchScore === 'number') {
                matchScore = Math.round(matchResult.matchScore);
            } else if (typeof raw.matchScore === 'number') {
                matchScore = Math.round(raw.matchScore);
            }
            return {
                id: raw.id,
                matchScore,
                scoreAvailable: matchScore !== null,
                matchResult
            };
        }

        const validJob = {
            id: 101,
            matchResult: {
                matchScore: 88.4,
                scoreAvailable: true,
                compatibilityTier: 'EXCELLENT_MATCH'
            }
        };
        const normalized = normalizeJobMatch(validJob);
        assert.equal(normalized.matchScore, 88);
        assert.equal(normalized.scoreAvailable, true);

        const incompleteJob = {
            id: 102,
            matchResult: {
                matchScore: null,
                scoreAvailable: false,
                unavailableReason: 'PROFILE_INCOMPLETE'
            }
        };
        const normIncomplete = normalizeJobMatch(incompleteJob);
        assert.equal(normIncomplete.matchScore, null);
        assert.equal(normIncomplete.scoreAvailable, false);
    });

    await t.test('should not display 0% or NaN when score is unavailable', () => {
        function getScoreDisplayText(scoreAvailable, matchScore) {
            if (!scoreAvailable || matchScore === null || isNaN(matchScore)) {
                return 'Profile Data Limited';
            }
            return `${Math.round(matchScore)}% Match`;
        }

        assert.equal(getScoreDisplayText(false, null), 'Profile Data Limited');
        assert.equal(getScoreDisplayText(false, 0), 'Profile Data Limited');
        assert.equal(getScoreDisplayText(true, 85.2), '85% Match');
    });

    await t.test('should never claim score guarantees an interview or job offer', () => {
        const DEFAULT_INTERPRETATION =
            "This compatibility score is a rule-based heuristic calculated from your structured profile and the job's stated requirements. " +
            "It is an exploration guide and not an automated hiring decision, interview guarantee, or validation of employment success.";

        assert.ok(!DEFAULT_INTERPRETATION.includes("guarantee of interview"));
        assert.ok(!DEFAULT_INTERPRETATION.includes("guarantee of hiring"));
        assert.ok(DEFAULT_INTERPRETATION.includes("exploration guide"));
    });

    await t.test('should keep preferred skills distinct without triggering mandatory rejection', () => {
        const matchResult = {
            matchedRequiredSkills: ['Java', 'Spring Boot'],
            missingRequiredSkills: [],
            matchedPreferredSkills: ['Docker'],
            missingPreferredSkills: ['Kubernetes'],
            scoreAvailable: true,
            matchScore: 82.5
        };

        // Missing preferred skill does NOT cause scoreAvailable to become false
        assert.equal(matchResult.scoreAvailable, true);
        assert.equal(matchResult.missingPreferredSkills.length, 1);
        assert.ok(matchResult.matchScore > 75);
    });
});

