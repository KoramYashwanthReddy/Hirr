# preference frontend/backend evidence

Mapping declarations:

- src/main/java/com/hyrrapp/modules/preference/controller/UserPreferenceController.java:L15 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/preference/controller/UserPreferenceController.java:L21 — @GetMapping
- src/main/java/com/hyrrapp/modules/preference/controller/UserPreferenceController.java:L29 — @PutMapping
- src/main/java/com/hyrrapp/modules/preference/controller/UserPreferenceController.java:L38 — @PatchMapping
- src/main/java/com/hyrrapp/modules/preference/controller/UserPreferenceController.java:L47 — @PostMapping("/reset")

Frontend candidates:

- frontend\app\user\jobs\preferences-match-modal\preferences-match-modal.css
- frontend\app\user\jobs\preferences-match-modal\preferences-match-modal.html
- frontend\app\user\jobs\preferences-match-modal\preferences-match-modal.js
- frontend\app\user\jobs\preferences-modal\preferences-modal.css
- frontend\app\user\jobs\preferences-modal\preferences-modal.html
- frontend\app\user\jobs\preferences-modal\preferences-modal.js
- frontend\app\user\settings\forms\recommendation-preferences\recommendation-preferences.css
- frontend\app\user\settings\forms\recommendation-preferences\recommendation-preferences.html
- frontend\app\user\settings\forms\recommendation-preferences\recommendation-preferences.js
- frontend\tests\module71-personalized-search-preferences.test.mjs

Exact API client pairing is not established.

```mermaid
sequenceDiagram
 participant UI as Frontend candidate
 participant S as Security chain
 participant C as preference controllers
 UI->>S: HTTP request; exact route unknown
 S->>C: Continue when policy permits
 C-->>UI: Contract requires endpoint audit
```
