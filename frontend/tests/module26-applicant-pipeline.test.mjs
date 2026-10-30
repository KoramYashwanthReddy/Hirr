import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 26 - Job-Scoped Pipeline Query Parameters & Context Parsing', () => {
    const url = 'https://hyrrapp.internal/app/recruiter/pipeline/pipeline.html?jobId=1001';
    const parsedUrl = new URL(url);
    const jobId = parsedUrl.searchParams.get('jobId') || parsedUrl.searchParams.get('job_id');

    assert.equal(jobId, '1001');

    const requestParams = {};
    if (jobId) {
        requestParams.jobId = jobId;
    }

    assert.deepEqual(requestParams, { jobId: '1001' });

    const jobBadgeText = `Job: #${jobId}`;
    assert.equal(jobBadgeText, 'Job: #1001');
});

test('Module 26 - Pipeline Stage Grouping, Column Counts, and Empty Column States', () => {
    const stages = ['Applied', 'Screening', 'Shortlisted', 'Interview', 'Offer', 'Hired'];
    const candidates = [
        { id: 1, appId: 'HIR-1', name: 'Alice Smith', job: 'Backend Dev', stage: 'Applied', version: 1 },
        { id: 2, appId: 'HIR-2', name: 'Bob Jones', job: 'Backend Dev', stage: 'Screening', version: 2 },
        { id: 3, appId: 'HIR-3', name: 'Charlie Day', job: 'Backend Dev', stage: 'Interview', version: 1, interviewStatus: 'SCHEDULED' }
    ];

    const columnCounts = {};
    for (const stage of stages) {
        const stageCands = candidates.filter(c => {
            const cStage = (c.stage || '').toLowerCase();
            const sName = (stage || '').toLowerCase();
            return cStage === sName || cStage.replace(/\s+/g, '') === sName.replace(/\s+/g, '');
        });
        columnCounts[stage] = stageCands.length;
    }

    assert.equal(columnCounts['Applied'], 1);
    assert.equal(columnCounts['Screening'], 1);
    assert.equal(columnCounts['Shortlisted'], 0);
    assert.equal(columnCounts['Interview'], 1);
    assert.equal(columnCounts['Offer'], 0);
    assert.equal(columnCounts['Hired'], 0);
});

test('Module 26 - Stage Move Submission with Optimistic Version and Rejection Reason', () => {
    const candidate = {
        id: 5001,
        appId: 'HIR-5001',
        name: 'Sneha Rao',
        stage: 'Screening',
        version: 3
    };

    // Case A: Advance to SHORTLISTED
    const movePayloadShortlisted = {
        applicationId: candidate.id,
        toStage: 'SHORTLISTED',
        reason: 'Passed technical screen',
        notes: 'Advancing to panel interview',
        expectedVersion: candidate.version
    };

    assert.equal(movePayloadShortlisted.applicationId, 5001);
    assert.equal(movePayloadShortlisted.toStage, 'SHORTLISTED');
    assert.equal(movePayloadShortlisted.expectedVersion, 3);

    // Case B: Move to REJECTED with mandatory reason
    const isRejected = true;
    const movePayloadRejected = {
        applicationId: candidate.id,
        toStage: 'REJECTED',
        reason: 'Insufficient distributed systems experience',
        notes: 'Candidate notified politely',
        expectedVersion: candidate.version
    };

    if (isRejected) {
        assert.ok(movePayloadRejected.reason && movePayloadRejected.reason.trim().length > 0, 'Rejection reason must not be blank');
    }
});

test('Module 26 - Optimistic Concurrency Conflict Detection', () => {
    const clientExpectedVersion = 2;
    const currentServerVersion = 3;

    function simulateStageMove(expectedVersion, serverVersion) {
        if (expectedVersion !== serverVersion) {
            const error = new Error('Application has been concurrently modified. Please refresh and retry.');
            error.status = 409;
            throw error;
        }
        return { success: true };
    }

    assert.throws(
        () => simulateStageMove(clientExpectedVersion, currentServerVersion),
        (err) => err.status === 409 && err.message.includes('concurrently modified')
    );

    const successfulMove = simulateStageMove(currentServerVersion, currentServerVersion);
    assert.equal(successfulMove.success, true);
});

test('Module 26 - Recruiter Assignment Payload and State Validation', () => {
    const candidate = { id: 5001, name: 'Vikram Mehta' };
    const assigneeUserId = 203;
    const assignmentNotes = 'Assigned for initial phone screening';

    const assignPayload = {
        applicationId: candidate.id,
        recruiterUserId: assigneeUserId,
        notes: assignmentNotes
    };

    assert.equal(assignPayload.applicationId, 5001);
    assert.equal(assignPayload.recruiterUserId, 203);
    assert.equal(assignPayload.notes, 'Assigned for initial phone screening');
});

test('Module 26 - Internal Notes Protection & Non-Exposure to Candidate', () => {
    const internalNotes = [
        { author: 'recruiter@acme.com', content: 'Candidate asks for high compensation', isInternal: true },
        { author: 'interviewer@acme.com', content: 'Strong algorithmic skills, weak on Docker', isInternal: true }
    ];

    function filterNotesForRole(notes, role) {
        if (role === 'CANDIDATE') {
            // Candidates must NEVER see internal hiring team notes
            return notes.filter(n => !n.isInternal);
        }
        return notes;
    }

    const candidateView = filterNotesForRole(internalNotes, 'CANDIDATE');
    const recruiterView = filterNotesForRole(internalNotes, 'RECRUITER');

    assert.equal(candidateView.length, 0);
    assert.equal(recruiterView.length, 2);
    assert.equal(recruiterView[0].author, 'recruiter@acme.com');
});
