# Module 31: Workflow State Machines

## 1. Overview of Workflow Lifecycles
Module 31 orchestrates and harmonizes the state transitions across multiple recruitment aggregates:
1. `JobOffer` State Machine
2. `PreHireWorkflow` State Machine
3. `Interview` & `ExternalCalendarEvent` State Machines
4. `RecruitmentReconciliationLog` State Machine

---

## 2. Offer-to-Onboarding State Machine Progression

```
   [ DRAFT ]
       |
       v (Send Offer)
   [ DELIVERED ]
       |
       +---> (Candidate Declines) --------> [ DECLINED ] (Terminal)
       |
       +---> (Expired / Withdrawn) -------> [ EXPIRED / RETRACTED ] (Terminal)
       |
       v (Candidate Accepts)
   [ ACCEPTED ] (Authoritative & Non-Compensable)
       |
       |  === Asynchronous Event / Reconciliation Boundary ===
       v
   [ PRE-HIRE INITIATED ]
       |
       v (Checks Verified)
   [ PRE-HIRE COMPLETED ]
       |
       v (HR Final Confirmation)
   [ FINAL CONFIRMED ] (Authoritative & Non-Compensable)
       |
       |  === Pipeline Synchronization ===
       v
   [ APPLICATION STATUS: HIRED ]
```

---

## 3. Interview Calendar Synchronization State Machine

```
   [ SCHEDULED ] (Internal Interview Canonical State)
       |
       v (Create External Event)
   [ PENDING ] (ExternalCalendarEvent)
       |
       +---> (Sync Success) ------------> [ SYNCED ]
       |
       +---> (Sync Failed / Timeout) ----> [ FAILED ]
                                              |
                                              v (Reconciliation Sweep)
                                          [ RESET TO PENDING ]
                                              |
                                              v (Retry Sync)
                                          [ SYNCED ]
       
   [ CANCELLED ] (Internal Interview Cancelled)
       |
       v (Authorized Compensation)
   [ CANCELLED ] (ExternalCalendarEvent Status Updated)
       |
       v (External API Call)
   [ EXTERNAL CALENDAR DELETED ]
```

---

## 4. Reconciliation Log State Machine

```
   +-------------------------------------------------------------+
   | Discrepancy Detected by Sweep / Trigger                     |
   +-------------------------------------------------------------+
                               |
                               v
                       [ DETECTED ]
                               |
               +---------------+---------------+
               |                               |
        (Remediation                    (Remediation
         Succeeded)                      Failed)
               |                               |
               v                               v
          [ RESOLVED ]                     [ FAILED ]
                                               |
                                               v (Manual Retry / Admin)
                                          [ RESOLVED ]
```

- **`DETECTED`:** Logged when an inconsistency query returns records (e.g., accepted offer without pre-hire workflow).
- **`RESOLVED`:** Logged when the corrective transaction successfully commits.
- **`FAILED`:** Set when remediation throws an unexpected exception, preserving the stack trace for operator review.
- **`IGNORED`:** Reserved for records where a business administrator acknowledges an intentional anomaly.

