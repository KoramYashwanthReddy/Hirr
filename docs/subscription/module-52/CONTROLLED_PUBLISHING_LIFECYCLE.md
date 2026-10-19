# Module 52: Controlled Plan Publishing Lifecycle & Workflow Reference

## 1. Lifecycle States

| Status | Editable? | Publicly Visible? | Resolvable by Checkout? | Description |
| :--- | :---: | :---: | :---: | :--- |
| `DRAFT` | Yes | No | No | Initial version draft created by administrator or cloned from existing version. |
| `VALIDATED` | Yes | No | No | Passed all structural and commercial validation checks; eligible for publication or approval. |
| `PENDING_APPROVAL` | No | No | No | Locked draft awaiting independent administrator sign-off. |
| `SCHEDULED` | No | No | No | Validated and approved draft queued for automated publication at a future timestamp. |
| `PUBLISHED` | No | Yes | Yes | Authoritative active version in public catalog. Terms are immutable. |
| `SUPERSEDED` | No | No | No | Previous published version replaced by newer published release. |
| `DEPRECATED` | No | No | No | Hidden from new public checkouts; existing subscriptions continue to renew. |
| `RETIRED` | No | No | No | Completely sunset version with no new subscriptions permitted. |
| `ARCHIVED` | No | No | No | Historical reference preserved for financial audit and compliance. |

## 2. Allowed Transitions

| Source Status | Target Status | Trigger | Guard Rules |
| :--- | :--- | :--- | :--- |
| `DRAFT` | `VALIDATED` | `validateDraftVersion` | Name not blank, Price >= 0, Currency supported, Interval supported. |
| `VALIDATED` | `DRAFT` | Editing / Updating | Draft edited after validation. |
| `VALIDATED` | `PENDING_APPROVAL` | `submitForApproval` | Validation check passes. |
| `PENDING_APPROVAL` | `VALIDATED` | `approveVersion` | Reviewer != Author (when separation of duties enabled). |
| `PENDING_APPROVAL` | `DRAFT` | `rejectVersion` | Rejection reason recorded; author notified. |
| `VALIDATED` | `SCHEDULED` | `schedulePublication` | Must be approved if policy requires; schedule within max days. |
| `SCHEDULED` | `VALIDATED` | `cancelScheduledPublication` | Schedule cancelled; scheduled time cleared. |
| `VALIDATED` / `SCHEDULED` | `PUBLISHED` | `publishImmediately` / Worker | Commercial mirror updated; previous version retired/superseded; cache evicted. |
| `PUBLISHED` | `DEPRECATED` | `deprecateVersion` | Preserves existing subscriptions; evicts catalog cache. |
| `PUBLISHED` / `DEPRECATED` | `RETIRED` | `retireVersion` | Validates active subscription count; records audit trail. |
