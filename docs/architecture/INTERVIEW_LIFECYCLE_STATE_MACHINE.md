# INTERVIEW LIFECYCLE STATE MACHINE SPECIFICATION

**Module:** 32 of 50 — Interview Service Foundation, Lifecycle & Evaluation  
**Architecture Standard:** HirrApp Enterprise Microservices  
**Date:** 2026-10-25  

---

## 1. State Model

HirrApp interviews follow an explicit, deterministic finite-state machine:

```
                     +------------+
                     |   DRAFT    |
                     +------------+
                       /        \
                      /          \
                     v            v
              +-----------+   +-----------+
              | SCHEDULED |-->| CANCELLED | (Terminal)
              +-----------+   +-----------+
                /   |   \           ^
               /    |    \          |
              v     |     v         |
     +-----------+  |  +-------------+
     | CONFIRMED |--+->| RESCHEDULED |
     +-----------+     +-------------+
       /       \             |
      /         \            v
     v           v     +-----------+
+-------------+ +-----+|  NO_SHOW  |
| IN_PROGRESS | |     |+-----------+
+-------------+ |
       |        |
       v        v
  +-----------+ +-------------------+
  | COMPLETED | | (Evaluations Open)|
  +-----------+ +-------------------+
```

---

## 2. Transition Matrix

| From State | Allowed Target States | Disallowed Transitions (Sample) | Error Code |
|:---|:---|:---|:---:|
| `DRAFT` | `SCHEDULED`, `CANCELLED` | `COMPLETED`, `IN_PROGRESS` | `INVALID_STATE_TRANSITION` |
| `SCHEDULED` | `CONFIRMED`, `RESCHEDULED`, `IN_PROGRESS`, `CANCELLED` | `COMPLETED`, `DRAFT` | `INVALID_STATE_TRANSITION` |
| `CONFIRMED` | `IN_PROGRESS`, `RESCHEDULED`, `CANCELLED`, `NO_SHOW` | `DRAFT`, `SCHEDULED` | `INVALID_STATE_TRANSITION` |
| `RESCHEDULED`| `CONFIRMED`, `IN_PROGRESS`, `RESCHEDULED`, `CANCELLED`, `NO_SHOW` | `DRAFT`, `COMPLETED` | `INVALID_STATE_TRANSITION` |
| `IN_PROGRESS`| `COMPLETED`, `CANCELLED`, `NO_SHOW` | `DRAFT`, `SCHEDULED`, `CONFIRMED` | `INVALID_STATE_TRANSITION` |
| `COMPLETED` | *None (Terminal)* | Any modification | `INVALID_STATE_TRANSITION` |
| `CANCELLED` | *None (Terminal)* | Any modification | `INVALID_STATE_TRANSITION` |
| `NO_SHOW` | `RESCHEDULED` | `COMPLETED`, `IN_PROGRESS` | `INVALID_STATE_TRANSITION` |\n