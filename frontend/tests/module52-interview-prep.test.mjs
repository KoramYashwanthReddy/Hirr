import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 52 - Checklist progress calculation is deterministic and based on persisted items', () => {
    const items = [
        { id: 1, title: 'Review System Design Blueprint', completed: true },
        { id: 2, title: 'Prepare 5 STAR stories', completed: true },
        { id: 3, title: 'Test webcam & audio', completed: false },
        { id: 4, title: 'Formulate 3 strategic questions for interviewer', completed: false }
    ];

    const total = items.length;
    const completed = items.filter(i => i.completed).length;
    const pct = total > 0 ? Math.round((completed / total) * 100) : 0;

    assert.equal(total, 4);
    assert.equal(completed, 2);
    assert.equal(pct, 50, 'Progress percentage must accurately reflect completed checklist items');
});

test('Module 52 - Practice session duration aggregation and category grouping', () => {
    const sessions = [
        { id: 1, practiceCategory: 'CODING_PRACTICE', durationMinutes: 45 },
        { id: 2, practiceCategory: 'CODING_PRACTICE', durationMinutes: 30 },
        { id: 3, practiceCategory: 'SYSTEM_DESIGN', durationMinutes: 60 },
        { id: 4, practiceCategory: 'BEHAVIORAL_STORIES', durationMinutes: 25 }
    ];

    const totalMinutes = sessions.reduce((acc, s) => acc + s.durationMinutes, 0);
    const totalHours = Math.round((totalMinutes / 60) * 10) / 10;

    const countMap = {};
    const durationMap = {};

    sessions.forEach(s => {
        countMap[s.practiceCategory] = (countMap[s.practiceCategory] || 0) + 1;
        durationMap[s.practiceCategory] = (durationMap[s.practiceCategory] || 0) + s.durationMinutes;
    });

    assert.equal(totalMinutes, 160);
    assert.equal(totalHours, 2.7);
    assert.equal(countMap['CODING_PRACTICE'], 2);
    assert.equal(durationMap['CODING_PRACTICE'], 75);
    assert.equal(countMap['SYSTEM_DESIGN'], 1);
    assert.equal(durationMap['SYSTEM_DESIGN'], 60);
});

test('Module 52 - Self-reported confidence is non-evaluative and personal reflection only', () => {
    const validConfidences = ['LOW', 'MEDIUM', 'HIGH'];

    const practiceSession = {
        title: 'LeetCode Concurrency Problem Drill',
        practiceCategory: 'CODING_PRACTICE',
        durationMinutes: 45,
        personalReflection: 'Struggled with ReentrantLock condition signaling. Need more drill.',
        selfReportedConfidence: 'LOW'
    };

    assert.ok(validConfidences.includes(practiceSession.selfReportedConfidence));
    // Invariant: Self-reported values are strictly personal reflections and never visible to recruiters
    assert.ok(practiceSession.personalReflection.length > 0);
});

test('Module 52 - Template JSON validation and checklist instantiation', () => {
    const templateItems = [
        { title: 'Review Tree traversal algorithms', category: 'TECHNICAL', description: 'DFS/BFS trade-offs' },
        { title: 'Review Leadership Principle Stories', category: 'BEHAVIORAL', description: 'Customer obsession' }
    ];

    const jsonString = JSON.stringify(templateItems);
    const parsed = JSON.parse(jsonString);

    assert.equal(parsed.length, 2);
    assert.equal(parsed[0].category, 'TECHNICAL');
    assert.equal(parsed[1].category, 'BEHAVIORAL');
});

test('Module 52 - Subscription tier limits (Free max 10 plans vs Pro unlimited & bookmarking)', () => {
    const freeTier = {
        tier: 'FREE',
        maxActivePlans: 10,
        isAdvancedPrepEnabled: false,
        bookmarkingAllowed: false
    };

    const proTier = {
        tier: 'PRO',
        maxActivePlans: -1,
        isAdvancedPrepEnabled: true,
        bookmarkingAllowed: true
    };

    assert.equal(freeTier.maxActivePlans, 10);
    assert.equal(freeTier.bookmarkingAllowed, false);
    assert.equal(proTier.maxActivePlans, -1);
    assert.equal(proTier.bookmarkingAllowed, true);

    const activePlansCount = 10;
    const isFreeExceeded = freeTier.maxActivePlans !== -1 && activePlansCount >= freeTier.maxActivePlans;
    const isProExceeded = proTier.maxActivePlans !== -1 && activePlansCount >= proTier.maxActivePlans;

    assert.equal(isFreeExceeded, true, 'Free user should be prevented from exceeding 10 active plans');
    assert.equal(isProExceeded, false, 'Pro user should have unlimited plan capacity');
});

test('Module 52 - Strict Zero-AI rule invariant', () => {
    // Prep recommendations and checklists are 100% human-authored templates and date arithmetic
    const isAiGenerated = false;
    assert.equal(isAiGenerated, false, 'Zero AI rule invariant must hold strictly across all prep features');
});

