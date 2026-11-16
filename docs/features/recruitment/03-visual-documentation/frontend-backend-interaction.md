# recruitment frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L93 — @GetMapping("/api/v1/recruitment/analytics/funnel")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L111 — @GetMapping("/api/v1/recruitment/analytics/offers")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L125 — @GetMapping("/api/v1/recruitment/analytics/interviews")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L143 — @GetMapping("/api/v1/recruitment/analytics/durations")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L156 — @GetMapping("/api/v1/recruitment/analytics/operations")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L167 — @GetMapping("/api/v1/recruitment/analytics/export")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L194 — @PostMapping("/api/v1/recruitment/analytics/reconcile")
- src/main/java/com/hyrrapp/modules/recruitment/analytics/controller/RecruitmentAnalyticsController.java:L209 — @GetMapping("/api/recruiter/analytics")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L25 — @RequestMapping("/api/v1/recruiter/calibration")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L50 — @GetMapping("/workspaces")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L60 — @GetMapping("/workspaces/{workspaceId}")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L74 — @GetMapping("/workspaces/{workspaceId}/reviewers")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L84 — @GetMapping("/workspaces/{workspaceId}/scorecard-matrix")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L98 — @GetMapping("/workspaces/{workspaceId}/topics")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L108 — @PostMapping("/workspaces/{workspaceId}/topics")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L120 — @PostMapping("/topics/{topicId}/resolve")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L131 — @PostMapping("/topics/{topicId}/comments")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L147 — @GetMapping("/workspaces/{workspaceId}/actions")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L157 — @PostMapping("/workspaces/{workspaceId}/actions")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L169 — @PostMapping("/actions/{actionItemId}/resolve")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L184 — @PostMapping("/workspaces/{workspaceId}/consensus")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L195 — @GetMapping("/workspaces/{workspaceId}/consensus-history")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L209 — @GetMapping("/workspaces/{workspaceId}/readiness")
- src/main/java/com/hyrrapp/modules/recruitment/calibration/controller/HiringCalibrationController.java:L219 — @PostMapping("/workspaces/{workspaceId}/official-decision")
- src/main/java/com/hyrrapp/modules/recruitment/compensation/controller/SalaryComparisonController.java:L24 — @RequestMapping({"/api/v1/salary-transparency", "/api/candidate/salary-transparency", "/api/v1/candidate/salary-transparency"})
- src/main/java/com/hyrrapp/modules/recruitment/compensation/controller/SalaryComparisonController.java:L31 — @GetMapping("/job/{jobId}")
- src/main/java/com/hyrrapp/modules/recruitment/compensation/controller/SalaryComparisonController.java:L39 — @GetMapping("/offer/{offerId}")
- src/main/java/com/hyrrapp/modules/recruitment/compensation/controller/SalaryComparisonController.java:L52 — @PostMapping("/compare")
- src/main/java/com/hyrrapp/modules/recruitment/compensation/controller/SalaryComparisonController.java:L67 — @GetMapping("/saved-comparisons")
- src/main/java/com/hyrrapp/modules/recruitment/compensation/controller/SalaryComparisonController.java:L80 — @GetMapping("/saved-comparisons/{id}")
- src/main/java/com/hyrrapp/modules/recruitment/compensation/controller/SalaryComparisonController.java:L91 — @PostMapping("/saved-comparisons")
- src/main/java/com/hyrrapp/modules/recruitment/compensation/controller/SalaryComparisonController.java:L102 — @PutMapping("/saved-comparisons/{id}")
- src/main/java/com/hyrrapp/modules/recruitment/compensation/controller/SalaryComparisonController.java:L114 — @DeleteMapping("/saved-comparisons/{id}")
- src/main/java/com/hyrrapp/modules/recruitment/consistency/controller/RecruitmentConsistencyOperationsController.java:L20 — @RequestMapping({"/api/v1/recruiter/consistency", "/api/v1/admin/recruitment/consistency"})
- src/main/java/com/hyrrapp/modules/recruitment/consistency/controller/RecruitmentConsistencyOperationsController.java:L31 — @GetMapping({"/health", "/status"})
- src/main/java/com/hyrrapp/modules/recruitment/consistency/controller/RecruitmentConsistencyOperationsController.java:L42 — @GetMapping("/discrepancies")
- src/main/java/com/hyrrapp/modules/recruitment/consistency/controller/RecruitmentConsistencyOperationsController.java:L53 — @PostMapping("/reconcile/sweep")
- src/main/java/com/hyrrapp/modules/recruitment/consistency/controller/RecruitmentConsistencyOperationsController.java:L66 — @PostMapping("/reconcile/offer/{offerId}")
- src/main/java/com/hyrrapp/modules/recruitment/consistency/controller/RecruitmentConsistencyOperationsController.java:L80 — @PostMapping("/reconcile/hiring/{confirmationId}")
- src/main/java/com/hyrrapp/modules/recruitment/consistency/controller/RecruitmentConsistencyOperationsController.java:L94 — @PostMapping("/reconcile/interview/{interviewId}")
- src/main/java/com/hyrrapp/modules/recruitment/consistency/controller/RecruitmentConsistencyOperationsController.java:L108 — @PostMapping("/compensate/interview/{interviewId}")
- src/main/java/com/hyrrapp/modules/recruitment/consistency/controller/RecruitmentConsistencyOperationsController.java:L123 — @PostMapping("/compensate/offer/{offerId}")
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateCommunicationController.java:L18 — @RequestMapping({"/api/candidate/communications", "/api/v1/candidate/communications"})
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateCommunicationController.java:L25 — @GetMapping("/my")
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateCommunicationController.java:L33 — @PostMapping("/{communicationId}/read")
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateCommunicationController.java:L42 — @PostMapping("/{communicationId}/reply")
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateOfferController.java:L23 — @RequestMapping({"/api/candidate/offers", "/api/v1/candidate/offers"})
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateOfferController.java:L31 — @GetMapping
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateOfferController.java:L42 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateOfferController.java:L51 — @PostMapping("/{id}/viewed")
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateOfferController.java:L59 — @GetMapping("/{id}/document")
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateOfferController.java:L73 — @PostMapping("/{id}/counterproposal")
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateOfferController.java:L83 — @PostMapping("/{id}/accept")
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidateOfferController.java:L93 — @PostMapping("/{id}/decline")
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidatePreHireController.java:L18 — @RequestMapping({"/api/candidate/pre-hire", "/api/v1/candidate/pre-hire"})
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidatePreHireController.java:L25 — @GetMapping("/my-workflow")
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidatePreHireController.java:L32 — @PostMapping("/cases/{caseId}/submit-evidence")
- src/main/java/com/hyrrapp/modules/recruitment/controller/CandidatePreHireController.java:L41 — @GetMapping("/cases/{caseId}/evidence")
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L35 — @RequestMapping({"/api/recruitment/decisions", "/api/v1/recruitment/decisions"})
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L83 — @GetMapping("/eligibility")
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L95 — @PostMapping("/draft")
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L107 — @PostMapping
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L119 — @PostMapping("/{id}/approve")
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L133 — @PostMapping("/{id}/reject")
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L148 — @PostMapping("/{id}/return")
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L163 — @PostMapping("/{id}/supersede")
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L176 — @PostMapping("/{id}/override")
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L190 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L201 — @GetMapping("/{id}/history")
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L213 — @GetMapping("/pending")
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L227 — @GetMapping("/applications/{applicationId}")
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L239 — @GetMapping("/offer-eligibility/{applicationId}")
- src/main/java/com/hyrrapp/modules/recruitment/controller/HiringCollaborationController.java:L251 — @GetMapping
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L35 — @RequestMapping({"/api/recruitment/offers", "/api/v1/recruitment/offers"})
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L82 — @PostMapping("/validate")
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L93 — @PostMapping("/draft")
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L104 — @PostMapping
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L115 — @PostMapping("/{id}/approve")
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L128 — @PostMapping("/{id}/reject")
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L142 — @PostMapping("/{id}/return")
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L156 — @PostMapping("/{id}/supersede")
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L168 — @PostMapping("/{id}/document")
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L179 — @GetMapping("/{id}/document")
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L202 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L213 — @GetMapping("/{id}/history")
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L224 — @GetMapping("/applications/{applicationId}")
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L235 — @GetMapping("/pending")
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L248 — @GetMapping("/{id}/delivery-eligibility")
- src/main/java/com/hyrrapp/modules/recruitment/controller/JobOfferController.java:L260 — @GetMapping
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterCommunicationController.java:L29 — @RequestMapping({"/api/recruitment/communications", "/api/v1/recruitment/communications", "/api/recruiter/communications"})
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterCommunicationController.java:L77 — @PostMapping("/send")
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterCommunicationController.java:L88 — @GetMapping("/application/{applicationId}")
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterCommunicationController.java:L98 — @GetMapping("/candidate/{candidateId}")
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterCommunicationController.java:L108 — @GetMapping("/{id}")
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterCommunicationController.java:L118 — @PostMapping("/{id}/resend")
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterCommunicationController.java:L129 — @GetMapping("/{id}/delivery-attempts")
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterCommunicationController.java:L139 — @GetMapping("/templates")
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterCommunicationController.java:L148 — @PostMapping("/templates/preview")
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterCommunicationController.java:L161 — @GetMapping
- src/main/java/com/hyrrapp/modules/recruitment/controller/RecruiterOfferDeliveryController.java:L28 — @RequestMapping({"/api/recruitment/offers", "/api/v1/recruitment/offers"})

Frontend candidates:

- frontend\app\company-owner\business\subscription-billing\modules\recruitment-quotas.js
- frontend\app\company-owner\recruitment\applications\applications.api.js
- frontend\app\company-owner\recruitment\applications\applications.css
- frontend\app\company-owner\recruitment\applications\applications.html
- frontend\app\company-owner\recruitment\applications\applications.js
- frontend\app\company-owner\recruitment\candidates\candidates.api.js
- frontend\app\company-owner\recruitment\candidates\candidates.css
- frontend\app\company-owner\recruitment\candidates\candidates.html
- frontend\app\company-owner\recruitment\candidates\candidates.js
- frontend\app\company-owner\recruitment\interviews\interviews.api.js
- frontend\app\company-owner\recruitment\interviews\interviews.css
- frontend\app\company-owner\recruitment\interviews\interviews.html
- frontend\app\company-owner\recruitment\interviews\interviews.js
- frontend\app\company-owner\recruitment\jobs\jobs.api.js
- frontend\app\company-owner\recruitment\jobs\jobs.css
- frontend\app\company-owner\recruitment\jobs\jobs.html
- frontend\app\company-owner\recruitment\jobs\jobs.js
- frontend\app\company-owner\recruitment\talent-pool\talent-pool.api.js
- frontend\app\company-owner\recruitment\talent-pool\talent-pool.css
- frontend\app\company-owner\recruitment\talent-pool\talent-pool.html

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as recruitment controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
