# HIRRAPP — RECOMMENDATION ENGINE
## MODULE 04: REST API & FRONTEND INTEGRATION SPECIFICATION

### 1. REST API Endpoints
All endpoints are mounted under base path `/api/v1/recommendations/config` and return the standard enterprise wrapper `ApiResponse<T>`.

| HTTP Method | Path | Security / PreAuthorize | Description |
|---|---|---|---|
| `GET` | `/effective` | `isAuthenticated()` | Returns the effective recommendation configuration (global or tenant if `companyId` param provided). |
| `GET` | `/global` | `hasAnyRole('ADMIN', 'SUPER_ADMIN')` | Returns persisted global recommendation configuration. |
| `PUT` | `/global` | `hasAnyRole('ADMIN', 'SUPER_ADMIN')` | Updates and activates global recommendation settings. |
| `PUT` | `/tenant/{companyId}` | `hasAnyRole('SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN')` | Updates company-specific tenant recommendation settings. |
| `GET` | `/flags` | `isAuthenticated()` | Returns all available recommendation feature flags with their evaluation status. |

---

### 2. Frontend Administrative Console Integration
* **HTML Console View**:
  `src/main/resources/static/app/admin/recommendations/index.html`
* **Enterprise CSS Styling**:
  `src/main/resources/static/app/admin/recommendations/recommendation-config.css`
* **Vanilla JavaScript Controller**:
  `src/main/resources/static/app/admin/recommendations/recommendation-config.js`

#### UI Capabilities:
1. **Scope Switching**: Seamlessly toggle between Platform Global settings and Tenant Organization overrides.
2. **Interactive Toggles**: Master engine switch and 8 category switches (`Jobs`, `Similar Jobs`, `Companies`, `People`, `Candidates`, `Skills`, `Hiring Actions`, `Interview Prep`).
3. **Numeric Bounded Inputs**: Client-side validation for default limit (`1-50`), max limit (`1-100`), match score (`0-100%`), cache TTL, and refresh interval.
4. **Dynamic Feature Flag Table**: Displays all registered feature flags, real-time evaluation status (`ENABLED` / `DISABLED`), and runtime source badge.
5. **Enterprise Feedback**: Accessible loading spinners, non-blocking toast notifications, and destructive confirmation modals on reset.
6. **Zero External Frontend Frameworks**: Implemented purely in HTML5, CSS3, and ES6+ Vanilla JavaScript.
