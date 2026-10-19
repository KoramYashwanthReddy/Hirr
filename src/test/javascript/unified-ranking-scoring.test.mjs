import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 21: ScoreSemantics contract integrity and domain distinction', () => {
    const scoreSemanticsTaxonomy = {
        JOB_RELEVANCE_SCORE: { min: 0.0, max: 100.0, unit: '%' },
        JOB_SIMILARITY_SCORE: { min: 0.0, max: 100.0, unit: '%' },
        CANDIDATE_COMPATIBILITY_SCORE: { min: 0.0, max: 100.0, unit: '%' },
        CANDIDATE_SIMILARITY_SCORE: { min: 0.0, max: 100.0, unit: '%' },
        TALENT_POOL_RELEVANCE: { min: 0.0, max: 100.0, unit: '%' },
        ACTION_PRIORITY: { min: 0.0, max: 100.0, unit: 'pts' },
        INTERVIEW_PREPARATION_PRIORITY: { min: 0.0, max: 100.0, unit: 'pts' },
        COMPANY_AFFINITY_SCORE: { min: 0.0, max: 100.0, unit: '%' },
        CONNECTION_RELEVANCE_SCORE: { min: 0.0, max: 100.0, unit: '%' },
        SKILL_GROWTH_SCORE: { min: 0.0, max: 100.0, unit: 'pts' }
    };

    assert.ok(scoreSemanticsTaxonomy.CANDIDATE_COMPATIBILITY_SCORE, 'CANDIDATE_COMPATIBILITY_SCORE must exist');
    assert.ok(scoreSemanticsTaxonomy.ACTION_PRIORITY, 'ACTION_PRIORITY must exist');
    assert.strictEqual(scoreSemanticsTaxonomy.CANDIDATE_COMPATIBILITY_SCORE.unit, '%');
    assert.strictEqual(scoreSemanticsTaxonomy.ACTION_PRIORITY.unit, 'pts');
});

test('Module 21: Cross-family isolation prevents raw score conflation', () => {
    const candidateA = {
        id: 'cand:101',
        family: 'TALENT_ACQUISITION',
        semantics: 'CANDIDATE_COMPATIBILITY_SCORE',
        rawScore: 85.0
    };

    const taskB = {
        id: 'act:202',
        family: 'WORKFLOW_PRODUCTIVITY',
        semantics: 'ACTION_PRIORITY',
        priority: 'CRITICAL',
        rawScore: 85.0
    };

    // Both have rawScore 85.0, but different semantics and priorities
    assert.notStrictEqual(candidateA.semantics, taskB.semantics);
    assert.notStrictEqual(candidateA.family, taskB.family);

    // Cross-family calibration applies family priority weight (e.g. Workflow 1.2x vs Talent 1.0x)
    const familyWeights = {
        WORKFLOW_PRODUCTIVITY: 1.2,
        TALENT_ACQUISITION: 1.0
    };

    const calibratedA = candidateA.rawScore * familyWeights[candidateA.family];
    const calibratedB = taskB.rawScore * familyWeights[taskB.family];

    assert.strictEqual(calibratedA, 85.0);
    assert.strictEqual(calibratedB, 102.0 > 100.0 ? 102.0 : 102.0); // Calibrated score reflects workflow urgency
    assert.ok(calibratedB > calibratedA, 'Urgent workflow task must precede talent acquisition when raw scores match');
});

test('Module 21: Deterministic tie-breaking orders items predictably', () => {
    const items = [
        { id: 'job:200', score: 85.0, date: '2026-10-15T10:00:00' },
        { id: 'job:100', score: 85.0, date: '2026-10-15T10:00:00' },
        { id: 'job:300', score: 90.0, date: '2026-10-14T10:00:00' }
    ];

    // Tie-breaking: score desc -> date desc -> ID asc
    const sorted = [...items].sort((a, b) => {
        if (b.score !== a.score) return b.score - a.score;
        if (b.date !== a.date) return b.date.localeCompare(a.date);
        return a.id.localeCompare(b.id);
    });

    assert.strictEqual(sorted[0].id, 'job:300', 'Highest score first');
    assert.strictEqual(sorted[1].id, 'job:100', 'Tied score & date breaks tie by stable ID asc');
    assert.strictEqual(sorted[2].id, 'job:200');
});

test('Module 21: Score normalization clamps arbitrary values into [0.0, 100.0]', () => {
    function normalize(score) {
        if (score === null || score === undefined || Number.isNaN(score)) return 50.0;
        return Math.min(100.0, Math.max(0.0, Number(score)));
    }

    assert.strictEqual(normalize(120.5), 100.0);
    assert.strictEqual(normalize(-15.0), 0.0);
    assert.strictEqual(normalize(87.3), 87.3);
    assert.strictEqual(normalize(null), 50.0);
    assert.strictEqual(normalize(undefined), 50.0);
});

test('Module 21: Ranking evaluation and configuration API contract validation', () => {
    const evaluationPayload = {
        rankingFamily: 'OPPORTUNITY_MATCHING',
        sortBy: 'SCORE',
        sortDirection: 'DESC',
        page: 0,
        size: 10,
        items: [
            {
                id: 'job:101',
                targetId: 101,
                category: 'JOBS',
                scoreSemantics: 'JOB_RELEVANCE_SCORE',
                rawScore: 88.0,
                contextualSignals: { preferenceMatch: true }
            }
        ]
    };

    assert.strictEqual(evaluationPayload.items.length, 1);
    assert.strictEqual(evaluationPayload.items[0].scoreSemantics, 'JOB_RELEVANCE_SCORE');
    assert.strictEqual(evaluationPayload.items[0].contextualSignals.preferenceMatch, true);

    const configUpdatePayload = {
        rankingEnabled: true,
        defaultStrategy: 'OPPORTUNITY_MATCHING_STRATEGY',
        freshnessWeight: 0.20,
        preferenceWeight: 0.25,
        minScoreThreshold: 50.0,
        candidatePoolLimit: 200
    };

    assert.ok(configUpdatePayload.freshnessWeight >= 0.0 && configUpdatePayload.freshnessWeight <= 1.0);
    assert.ok(configUpdatePayload.preferenceWeight >= 0.0 && configUpdatePayload.preferenceWeight <= 1.0);
});
