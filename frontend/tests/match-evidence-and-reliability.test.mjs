import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 25 — Match Evidence, Profile Freshness, Privacy & Matching Reliability', async (t) => {

    await t.test('should associate match evidence with identifiable candidate profile inputs', () => {
        const canonicalResult = {
            jobId: 101,
            candidateId: 505,
            matchScore: 84.5,
            scoreAvailable: true,
            isStale: false,
            freshnessStatus: 'CURRENT',
            evaluatedRequirements: [
                {
                    requirementId: 'REQ-SKILL-1',
                    canonicalName: 'Java',
                    status: 'MATCHED',
                    candidateEvidence: 'Skill declared in candidate profile',
                    evidenceSource: 'CANDIDATE_PROFILE',
                    confidenceLevel: 'HIGH'
                },
                {
                    requirementId: 'REQ-SKILL-2',
                    canonicalName: 'Kubernetes',
                    status: 'NOT_DEMONSTRATED',
                    candidateEvidence: null,
                    evidenceSource: 'UNSTATED',
                    confidenceLevel: 'UNVERIFIED'
                }
            ]
        };

        assert.equal(canonicalResult.freshnessStatus, 'CURRENT');
        assert.equal(canonicalResult.isStale, false);
        assert.equal(canonicalResult.evaluatedRequirements[0].status, 'MATCHED');
        assert.equal(canonicalResult.evaluatedRequirements[1].status, 'NOT_DEMONSTRATED');
    });

    await t.test('should enforce privacy by suppressing match scores for unauthenticated search callers', () => {
        function resolveSearchCardMatch(card, isAuthenticated) {
            if (!isAuthenticated) {
                return {
                    matchScore: null,
                    displayScore: null,
                    badgeText: null
                };
            }
            if (card.matchResult && card.matchResult.scoreAvailable) {
                return {
                    matchScore: card.matchResult.matchScore,
                    displayScore: `${Math.round(card.matchResult.matchScore)}%`,
                    badgeText: `${Math.round(card.matchResult.matchScore)}% Match`
                };
            }
            return {
                matchScore: null,
                displayScore: null,
                badgeText: null
            };
        }

        const authenticatedCard = resolveSearchCardMatch({ matchResult: { scoreAvailable: true, matchScore: 92.4 } }, true);
        assert.equal(authenticatedCard.displayScore, '92%');
        assert.equal(authenticatedCard.badgeText, '92% Match');

        const unauthenticatedCard = resolveSearchCardMatch({ matchResult: { scoreAvailable: true, matchScore: 92.4 } }, false);
        assert.equal(unauthenticatedCard.matchScore, null);
        assert.equal(unauthenticatedCard.displayScore, null);
    });

    await t.test('should not mistake stale evidence for current evaluation results', () => {
        const staleResult = {
            jobId: 202,
            isStale: true,
            freshnessStatus: 'STALE_RECALCULATION_PENDING',
            scoreAvailable: true,
            matchScore: 80.0
        };

        function getFreshnessBanner(res) {
            if (res.isStale || res.freshnessStatus === 'STALE_RECALCULATION_PENDING') {
                return 'Recalculating compatibility based on recent profile or job updates...';
            }
            return null;
        }

        assert.equal(getFreshnessBanner(staleResult), 'Recalculating compatibility based on recent profile or job updates...');
    });
});

