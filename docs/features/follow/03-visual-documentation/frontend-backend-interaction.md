# follow frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L25 — @RequestMapping
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L37 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L56 — @DeleteMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L75 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L96 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L117 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L139 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L151 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L165 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L183 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L200 — @DeleteMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L217 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L243 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L255 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L266 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L276 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L290 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L305 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L319 — @PostMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L337 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/follow/controller/FollowController.java:L354 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/follow/controller/RelationshipIntegrityController.java:L23 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/follow/controller/RelationshipIntegrityController.java:L29 — @PostMapping("/block")
- src/main/java/com/hyrrapp/modules/follow/controller/RelationshipIntegrityController.java:L37 — @DeleteMapping("/block/{targetId}")
- src/main/java/com/hyrrapp/modules/follow/controller/RelationshipIntegrityController.java:L46 — @GetMapping("/blocked")
- src/main/java/com/hyrrapp/modules/follow/controller/RelationshipIntegrityController.java:L56 — @GetMapping("/is-blocked")
- src/main/java/com/hyrrapp/modules/follow/controller/RelationshipIntegrityController.java:L68 — @PostMapping("/report")

Frontend candidates:

- frontend\app\user\settings\forms\people-unfollowed\people-unfollowed.css
- frontend\app\user\settings\forms\people-unfollowed\people-unfollowed.html
- frontend\app\user\settings\forms\people-unfollowed\people-unfollowed.js
- frontend\css\follow.css
- frontend\js\components\follow\follow-api.js
- frontend\js\components\follow\follow-button.js
- frontend\js\components\follow\follow-counts.js
- frontend\js\components\follow\follow-list.js
- frontend\js\components\follow\index.js
- frontend\js\components\follow\profile-card.js
- frontend\js\components\follow\relationship-modal.js
- frontend\tests\follow-components.test.mjs
- frontend\tests\platform-wide-following.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as follow controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
