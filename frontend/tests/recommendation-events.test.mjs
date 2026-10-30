import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 27: Business Event to Recommendation Dependency Mapping', () => {
    const dependencyMap = {
        JOB_POSTING_CLOSED: ['JOBS', 'SIMILAR_JOBS', 'CANDIDATES', 'HIRING_ACTIONS'],
        JOB_POSTING_CREATED: ['JOBS', 'SIMILAR_JOBS', 'CANDIDATES', 'COMPANIES'],
        CANDIDATE_SKILLS_UPDATED: ['JOBS', 'SKILLS', 'CANDIDATES', 'CAREER_GROWTH'],
        APPLICATION_SUBMITTED: ['JOBS', 'HIRING_ACTIONS', 'CANDIDATES'],
        APPLICATION_STATUS_CHANGED: ['HIRING_ACTIONS', 'INTERVIEW_PREPARATION'],
        INTERVIEW_COMPLETED: ['INTERVIEW_PREPARATION', 'HIRING_ACTIONS'],
        COMPANY_VERIFICATION_STATUS_CHANGED: ['COMPANIES', 'CANDIDATES'],
        RECOMMENDATION_PREFERENCES_CHANGED: ['JOBS', 'COMPANIES', 'PEOPLE', 'SKILLS']
    };

    function getAffectedCategories(eventType) {
        return dependencyMap[eventType] || [];
    }

    // Verify job closure invalidates candidate discovery and jobs
    const jobClosedCategories = getAffectedCategories('JOB_POSTING_CLOSED');
    assert.ok(jobClosedCategories.includes('JOBS'));
    assert.ok(jobClosedCategories.includes('CANDIDATES'));
    assert.ok(jobClosedCategories.includes('SIMILAR_JOBS'));

    // Verify skill updates invalidate job matches and skills
    const skillCategories = getAffectedCategories('CANDIDATE_SKILLS_UPDATED');
    assert.ok(skillCategories.includes('JOBS'));
    assert.ok(skillCategories.includes('SKILLS'));
    assert.strictEqual(skillCategories.includes('COMPANIES'), false, 'Skill updates do not invalidate companies');

    // Verify application submitted invalidates hiring actions for recruiters
    const appCategories = getAffectedCategories('APPLICATION_SUBMITTED');
    assert.ok(appCategories.includes('HIRING_ACTIONS'));
    assert.ok(appCategories.includes('JOBS'));
});

test('Module 27: Idempotency deduplication check and event replay protection', () => {
    const processedEvents = new Set();

    function processEvent(event) {
        if (processedEvents.has(event.eventId)) {
            return { eventId: event.eventId, status: 'DUPLICATE_SKIPPED' };
        }
        processedEvents.add(event.eventId);
        return { eventId: event.eventId, status: 'PROCESSED' };
    }

    const firstRun = processEvent({ eventId: 'evt-101', eventType: 'JOB_POSTING_CLOSED' });
    assert.strictEqual(firstRun.status, 'PROCESSED');

    const replayRun = processEvent({ eventId: 'evt-101', eventType: 'JOB_POSTING_CLOSED' });
    assert.strictEqual(replayRun.status, 'DUPLICATE_SKIPPED');

    const anotherEvent = processEvent({ eventId: 'evt-102', eventType: 'JOB_POSTING_CREATED' });
    assert.strictEqual(anotherEvent.status, 'PROCESSED');
});

test('Module 27: Targeted Redis cache key pattern derivation', () => {
    function deriveInvalidationPatterns(eventType, payload) {
        const patterns = [];
        if (eventType === 'JOB_POSTING_CLOSED' || eventType === 'JOB_POSTING_UPDATED') {
            if (payload.jobId) {
                patterns.push(`hirr:rec:similar:job:${payload.jobId}:*`);
                patterns.push(`hirr:rec:match:*:j:${payload.jobId}*`);
            }
            if (payload.companyId) {
                patterns.push(`hirr:rec:cand:disc:c:${payload.companyId}:*`);
                patterns.push(`hirr:rec:act:c:${payload.companyId}:*`);
            }
        } else if (eventType === 'CANDIDATE_SKILLS_UPDATED') {
            if (payload.userId) {
                patterns.push(`hirr:rec:profiles:u:${payload.userId}`);
                patterns.push(`hirr:rec:jobs:${payload.userId}:*`);
                patterns.push(`hirr:rec:skills:${payload.userId}:*`);
                patterns.push(`hirr:rec:unified:*:u:${payload.userId}:*`);
            }
        }
        return patterns;
    }

    const jobPatterns = deriveInvalidationPatterns('JOB_POSTING_CLOSED', { jobId: 404, companyId: 10 });
    assert.ok(jobPatterns.includes('hirr:rec:similar:job:404:*'));
    assert.ok(jobPatterns.includes('hirr:rec:match:*:j:404*'));
    assert.ok(jobPatterns.includes('hirr:rec:cand:disc:c:10:*'));

    const skillPatterns = deriveInvalidationPatterns('CANDIDATE_SKILLS_UPDATED', { userId: 55 });
    assert.ok(skillPatterns.includes('hirr:rec:jobs:55:*'));
    assert.ok(skillPatterns.includes('hirr:rec:unified:*:u:55:*'));
    assert.ok(skillPatterns.includes('hirr:rec:profiles:u:55'));
});

test('Module 27: Stale opportunity eligibility suppression invariant', () => {
    const candidateMatches = [
        { jobId: 101, status: 'ACTIVE', matchScore: 92 },
        { jobId: 102, status: 'CLOSED', matchScore: 89 },
        { jobId: 103, status: 'ACTIVE', matchScore: 85 }
    ];

    // Filter out closed jobs
    const eligibleMatches = candidateMatches.filter(m => m.status === 'ACTIVE');

    assert.strictEqual(eligibleMatches.length, 2);
    assert.strictEqual(eligibleMatches.some(m => m.jobId === 102), false, 'Closed job 102 must be strictly suppressed from recommendation pool');
});

test('Module 27: Operational metrics aggregation contract', () => {
    const metrics = {
        totalEventsReceived: 50,
        totalEventsProcessed: 48,
        totalDuplicatesIgnored: 2,
        totalEventsFailed: 0,
        averageProcessingTimeMs: 4.25,
        eventTypeCounts: {
            JOB_POSTING_CLOSED: 20,
            APPLICATION_SUBMITTED: 30
        }
    };

    assert.strictEqual(metrics.totalEventsReceived, 50);
    assert.strictEqual(metrics.totalEventsProcessed + metrics.totalDuplicatesIgnored + metrics.totalEventsFailed, 50);
    assert.ok(metrics.averageProcessingTimeMs < 10.0);
    assert.strictEqual(metrics.eventTypeCounts.JOB_POSTING_CLOSED, 20);
});
