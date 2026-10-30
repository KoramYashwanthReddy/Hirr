# Module 27 — Readiness Evaluation Rules & Logic

## 1. Objective
The Hiring Readiness Engine performs deterministic, server-side evaluation of all verification cases within a pre-hire workflow. It protects the organization by guaranteeing that no candidate is confirmed as hired without satisfying all mandatory prerequisites.

## 2. Evaluation Rules Algorithm

```
function evaluateReadiness(workflow, cases):
    mandatoryCount = count(cases where isMandatory == true)
    verifiedMandatoryCount = count(cases where isMandatory == true and status == VERIFIED)
    waivedMandatoryCount = count(cases where isMandatory == true and status == WAIVED)
    
    anyMandatoryFailed = exists(cases where isMandatory == true and status == FAILED)
    anyMandatoryAddInfo = exists(cases where isMandatory == true and status == ADDITIONAL_INFO_REQUIRED)
    anyMandatoryAwaitingSubmission = exists(cases where isMandatory == true and status in [AWAITING_CANDIDATE_INFO, NOT_STARTED])
    anyMandatoryUnderReview = exists(cases where isMandatory == true and status in [SUBMITTED, UNDER_REVIEW])
    
    if anyMandatoryFailed:
        readinessStatus = MANDATORY_CHECKS_FAILED
        isReady = false
    else if anyMandatoryAddInfo:
        readinessStatus = ADDITIONAL_INFO_REQUESTED
        isReady = false
    else if anyMandatoryAwaitingSubmission:
        readinessStatus = AWAITING_CANDIDATE_SUBMISSION
        isReady = false
    else if anyMandatoryUnderReview:
        readinessStatus = AWAITING_REVIEWER_ACTION
        isReady = false
    else if (verifiedMandatoryCount + waivedMandatoryCount == mandatoryCount):
        readinessStatus = READY_FOR_FINAL_CONFIRMATION
        isReady = true
    else:
        readinessStatus = BLOCKED
        isReady = false
        
    return ReadinessResult(readinessStatus, isReady, blockers)
```

## 3. Readiness Status Enumeration
- `READY_FOR_FINAL_CONFIRMATION`: All mandatory checks satisfied (`VERIFIED` or `WAIVED`). Confirmation button enabled.
- `AWAITING_CANDIDATE_SUBMISSION`: One or more mandatory checks awaiting candidate upload.
- `AWAITING_REVIEWER_ACTION`: Candidate has submitted evidence; reviewer action required.
- `ADDITIONAL_INFO_REQUESTED`: Reviewer requested additional documentation from candidate.
- `MANDATORY_CHECKS_FAILED`: One or more mandatory checks failed. Confirmation strictly blocked.
- `BLOCKED`: General workflow blockage.

## 4. Optional vs Mandatory Checks
- Non-mandatory checks (such as reference calls or voluntary disclosures where `isMandatory == false`) do not block hiring confirmation if still pending.
- This allows enterprise recruiters to confirm hiring on schedule while optional background checks conclude asynchronously.

