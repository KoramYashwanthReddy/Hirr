# Module 20 — Frontend Integration Guide

## 1. Overview
Module 20 provides frontend recruiters and hiring managers with a seamless API client adapter (`interview-planning.api.js`) for configuring structured interview loops and managing panel assignments directly within the recruiter workspace.

The adapter file is located at:
`src/main/resources/static/app/recruiter/interview-planning.api.js`

---

## 2. API Adapter Usage Examples

### 2.1 Initializing and Creating an Interview Plan
```javascript
import { interviewPlanningApi } from '/app/recruiter/interview-planning.api.js';

// 1. Create a draft interview plan
const newPlan = await interviewPlanningApi.createPlan({
    jobId: 45, // optional: omit for global company template
    name: "Senior Software Engineer Standard Loop",
    description: "4-stage technical and managerial assessment"
});
console.log("Plan created:", newPlan.id);

// 2. Add rounds to the plan
await interviewPlanningApi.addRound(newPlan.id, {
    roundName: "Recruiter Screen",
    roundType: "RECRUITER_SCREEN",
    sequenceOrder: 1,
    expectedDurationMinutes: 30,
    isRequired: true,
    objective: "Verify compensation expectations, notice period, and general background"
});

await interviewPlanningApi.addRound(newPlan.id, {
    roundName: "Technical Deep-Dive",
    roundType: "TECHNICAL",
    sequenceOrder: 2,
    expectedDurationMinutes: 60,
    isRequired: true,
    objective: "Assess algorithms, data structures, and problem-solving"
});

// 3. Activate the plan
const activePlan = await interviewPlanningApi.activatePlan(newPlan.id);
console.log("Plan activated:", activePlan.status); // ACTIVE
```

### 2.2 Planning an Interview for an Applicant
```javascript
// Schedule round 2 for an application currently in screening/shortlisted stage
const scheduledInterview = await interviewPlanningApi.planInterviewForApplication(applicationId, {
    planRoundId: roundId,
    scheduledAt: "2026-11-10T15:00:00",
    durationMinutes: 60,
    interviewType: "VIDEO",
    meetingPlatform: "Google Meet",
    meetingLink: "https://meet.google.com/abc-defg-hij",
    notes: "Requires screen-sharing environment setup"
});
```

### 2.3 Managing Interview Panel Assignments
```javascript
// 1. Fetch eligible interviewers
const interviewers = await interviewPlanningApi.getEligibleInterviewers();

// 2. Assign lead interviewer
const leadAssignment = await interviewPlanningApi.assignInterviewer(scheduledInterview.id, {
    interviewerId: interviewers[0].userId,
    role: "LEAD",
    notes: "Primary technical evaluator"
});

// 3. Reassign if conflict arises
await interviewPlanningApi.reassignInterviewer(scheduledInterview.id, leadAssignment.id, {
    newInterviewerId: interviewers[1].userId,
    reason: "Scheduled conflict with production deployment window",
    notes: "Briefing document provided"
});

// 4. View active assignments
const panel = await interviewPlanningApi.getInterviewAssignments(scheduledInterview.id);
```

---

## 3. UI/UX Workflow Guidelines
1. **Empty Round Guarding**: Disable the "Activate Plan" button in the UI if `rounds.length === 0`.
2. **Sequential Drag-and-Drop**: When recruiters drag and drop rounds to reorder them, send the complete ordered list of round IDs to `reorderRounds(planId, roundIds)`.
3. **Reassignment Dialog**: Prompt recruiters with a mandatory reason field when replacing an interviewer to maintain clear communication and auditability.

