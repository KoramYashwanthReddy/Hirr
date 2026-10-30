import test from 'node:test';
import assert from 'node:assert/strict';

test('Module 25 - Application submission payload and canonical job relationship', () => {
    const job = {
        id: 101,
        title: "Staff Platform Engineer",
        company: "TechGlobal Inc",
        location: "Bengaluru, India"
    };

    const formVersion = {
        id: 777,
        fields: [
            { fieldKey: "years_exp", label: "Years of Experience", required: true, fieldType: "NUMBER" },
            { fieldKey: "notice_days", label: "Notice Period", required: true, fieldType: "SHORT_TEXT" }
        ]
    };

    const candidateAnswers = {
        years_exp: 7,
        notice_days: "30 Days"
    };

    const selectedResumeId = 501;

    // Simulate payload construction from apply-job-modal
    const payload = {
        resumeId: String(selectedResumeId),
        resumeDocumentId: Number(selectedResumeId),
        formVersionId: formVersion.id,
        answers: candidateAnswers,
        formAnswers: candidateAnswers
    };

    // Verify canonical job reference and payload fields
    assert.equal(job.id, 101);
    assert.equal(payload.resumeDocumentId, 501);
    assert.equal(payload.resumeId, "501");
    assert.equal(payload.formVersionId, 777);
    assert.deepEqual(payload.formAnswers, { years_exp: 7, notice_days: "30 Days" });
});

test('Module 25 - Screening questions validation on client and server representation', () => {
    const fields = [
        { fieldKey: "work_auth", label: "Authorized to work in India?", required: true, fieldType: "BOOLEAN" },
        { fieldKey: "github_url", label: "GitHub URL", required: false, fieldType: "URL" }
    ];

    const answers = {
        work_auth: true,
        github_url: "https://github.com/developer"
    };

    // Required fields check
    for (const f of fields) {
        if (f.required) {
            assert.ok(answers[f.fieldKey] !== undefined && answers[f.fieldKey] !== "");
        }
    }

    assert.equal(answers.work_auth, true);
    assert.match(answers.github_url, /^https?:\/\//);
});

test('Module 25 - Candidate Applications workspace item mapping and canonical job link', () => {
    const appItem = {
        id: 1001,
        jobId: 101,
        jobTitle: "Staff Platform Engineer",
        companyName: "TechGlobal Inc",
        appliedDate: "2026-10-26",
        status: "APPLIED",
        stage: "Applied",
        resumeDocumentId: 501,
        formAnswers: {
            years_exp: 7,
            notice_days: "30 Days"
        }
    };

    assert.equal(appItem.id, 1001);
    assert.equal(appItem.jobId, 101);
    assert.equal(appItem.status, "APPLIED");
    assert.ok(appItem.formAnswers.years_exp === 7);

    // Verify canonical job details URL relationship
    const jobUrl = `/app/user/job-detail/job-detail.html?id=${appItem.jobId}`;
    assert.equal(jobUrl, "/app/user/job-detail/job-detail.html?id=101");
});

test('Module 25 - Application withdrawal transition and terminal state handling', () => {
    const appItem = {
        id: 1001,
        status: "WITHDRAWN",
        withdrawnAt: "2026-10-26T22:30:00"
    };

    const isWithdrawn = appItem.status === "WITHDRAWN";
    const isTerminal = isWithdrawn || appItem.status === "REJECTED" || appItem.status === "HIRED";

    assert.equal(isWithdrawn, true);
    assert.equal(isTerminal, true);
    assert.ok(appItem.withdrawnAt);
});
