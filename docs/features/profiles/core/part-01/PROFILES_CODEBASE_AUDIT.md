# HirrApp Profiles Module Codebase Audit

## 1. Audit Context

- **Audit date:** 2026-10-18 (client-local date, Asia/Calcutta).
- **Repository:** `D:\Projects\Full Stack\Java\careertrack-backend\careertrack-backend`; branch `main` (`origin/main`).
- **Scope:** Profile, account, company, membership, RBAC, company profile and adjacent auth/UI/database/test infrastructure.
- **Methods:** Read-only PowerShell, `rg --files`, targeted `rg -n`, and source inspection. No database was accessed and no test/build command was run.
- **Working tree:** Already contains extensive tracked modifications and untracked files, including changes in auth, user, company, billing, schema, static UI and tests. This audit reflects the visible working-tree contents, not a clean-branch baseline. No existing changes were overwritten.
- **Access limitations:** `AGENTS.md` and `.agents/` were absent at repository root. The repository consists primarily of a Java Spring Boot application and static HTML/CSS/JavaScript UI under `src/main/resources/static`; no separate TypeScript/SPA frontend was found in the inspected file listing. `.env` was intentionally not read. Repository-wide access was not exhaustively inspected file-by-file; inventory below is scoped to profile behavior and direct dependencies.

## 2. Executive Summary

**Maturity: Partial, with notable demonstrated defects.** The code has a persisted `UserProfile`, rich personal profile records, company records, a many-to-many-in-practice membership entity with company-scoped roles, invitation and ownership-transfer workflows, company-scoped permission checks, and profile/company UI/API code. These are meaningful foundations.

The strongest verified architecture finding is that user identity and personal profile data are split between `auth.entity.User` and one-to-one `user.entity.UserProfile`, while company role/title/department/contact data can be held per `CompanyMember`. A unique `(user_id, company_id)` pair permits multiple companies per person. Global `Role` and scoped `CompanyRole` coexist.

High-priority verified concerns:

1. `GET /api/profile/view/{userId}` and its alias return the same `FullProfileResponse` built for self, including email, phone, birthday, and all profile sections; `publicVisibility` is included as a field but is not checked in `ProfileServiceImpl.getFullProfileByUserId`. The endpoint is behind the global authenticated catch-all, but does not enforce profile privacy among authenticated users.
2. `CompanyViewController` returns synthesized company information for nonexistent IDs and fabricated fallback statistics/social links. This is not a faithful public-company record and can misrepresent identity or publication/verification state.
3. Company-profile editing UI contains stub save behavior and hard-coded presentation defaults; its API wrapper calls real endpoints, but those calls are not used by all visible edit/save paths. The backend update DTO advertises more fields than the controller persists.
4. Company management has method-level role checks and a central membership policy in several critical paths, but this pattern is not uniform across every endpoint (e.g. full verification and documents routes shown in `CompanyManagementController` rely on authentication at the method boundary and call services directly). Each such path needs service-level authorization verification; the observed controller alone does not prove the service lacks it.
5. No company switcher was found in the owner topbar; multiple pages instead infer a company from stored user data or local storage and some fall back to company ID `1`.

Subscription models are present and extensive, but the audit did not inspect their internals. The codebase contains a schema file with core company/member/profile tables and manual SQL scripts starting at `V19_1`; no core user/company/profile migration sequence was evident in `src/main/resources/db/manual`.

Audit coverage is targeted and evidence-based, not a full repository certification. Runtime, database, deployment, browser and test behavior remain unverified.

## 3. Current Architecture

### Backend

Java 21 / Spring Boot 4.1.1, Spring MVC, Spring Security, Spring Data JPA, and PostgreSQL-oriented SQL are indicated by `pom.xml`, `src/main/java`, and `src/main/resources/schema.sql`. Modules are organized under `com.hyrrapp.modules.*`. User account/authentication is under `auth`; personal profile under `user`; Company persistence is currently in `superadmin.entity.Company`, with membership/admin behavior under `company`.

### Frontend/UI

Static HTML, CSS and ES modules served from `src/main/resources/static`. Profile/company pages have per-feature API wrappers and use `/js/core/api-client.js`; the same application contains multiple role-specific app folders. These are not evidence of separate role-specific profile data models.

### Database

`src/main/resources/schema.sql` declares `users`, `companies`, `company_members`, `company_invitations`, `user_profiles` and related profile tables. Manual SQL additions are in `src/main/resources/db/manual`; visible filenames begin with V19. Hibernate entity mappings also define constraints/indexes. Actual deployed schema and whether `schema.sql` is applied in production were not verified.

### Authentication and authorization flow

`SecurityConfig` enables method security and JWT filtering. Its authorization rules require authentication for `/api/users/**` and `/api/company/**`; public company routes are under `/api/companies/public/**` and are not included in the listed public matcher excerpt, so the final `anyRequest().authenticated()` applies unless another matcher applies. Company membership checks in `CompanyAccessPolicyServiceImpl.enforceCompanyMembership` use the authenticated principal, active account state, active membership and optional company role; global ADMIN/SUPER_ADMIN are privileged bypasses.

### Data flow

```mermaid
flowchart LR
  Browser[Static profile/company UI] --> Client[api-client.js / feature API modules]
  Client --> Security[SecurityConfig + JWT filter]
  Security --> Controllers[ProfileController / CompanyManagementController / CompanyViewController]
  Controllers --> Services[ProfileServiceImpl / CompanyTeamService / CompanyAccessPolicyService]
  Services --> Repos[Spring Data repositories]
  Repos --> DB[(schema.sql entities and tables)]
```

### Evidenced relationship diagram

```mermaid
erDiagram
  USERS ||--o| USER_PROFILES : has
  USERS ||--o{ COMPANY_MEMBERS : joins
  COMPANIES ||--o{ COMPANY_MEMBERS : includes
  COMPANIES ||--o{ COMPANY_INVITATIONS : invites
  USERS ||--o{ COMPANY_INVITATIONS : invited_by
  USERS ||--o{ USER_EXPERIENCE_PROFILES : has
```

The last relationship is based on `UserExperienceProfile` repository/entity naming; it is separate from the many individual experience-section entities. No direct `User.companyId` field was found in `auth.entity.User`.

## 4. Complete Relevant File Inventory

Status values follow the requested classification. `Partial` means the artifact exists but does not provide the complete intended capability; it is not a code-quality score.

### Backend, domain and persistence

| File path | Layer | Responsibility / important symbols | Dependencies | Status | Findings |
|---|---|---|---|---|---|
| `src/main/java/com/hyrrapp/modules/auth/entity/User.java` | Backend | Account identity, global role, active/deleted state, some contact/profile fields; `companyMembers` relation | `Role`, `CompanyMember`, auth/user services | Partial | Profile attributes overlap with `UserProfile` and company membership fields. No company ID field. |
| `src/main/java/com/hyrrapp/modules/auth/entity/Role.java` | Backend | Global roles: USER, ADMIN, SUPER_ADMIN and company role names | Security and auth | Verified | Role enum mixes platform and company-role labels; actual company scope is separately persisted. |
| `src/main/java/com/hyrrapp/modules/user/entity/UserProfile.java` | Backend | One-to-one personal profile and visibility flags | `User`, profile service | Partial | `publicVisibility` defaults true; the observed public-by-ID service path does not filter on it. |
| `src/main/java/com/hyrrapp/modules/user/service/impl/ProfileServiceImpl.java` | Backend | Profile retrieval, updates, child-section CRUD and DTO assembly | User/profile repositories, follow, notifications | Defective | `getFullProfileByUserId` returns full DTO and does not check viewer/privacy. |
| `src/main/java/com/hyrrapp/modules/user/controller/ProfileController.java` | Backend/API | `/api/profile` and `/api/users/me/profile`, view and write routes | `ProfileService` | Partial | Public-by-ID route is authenticated by broad security rule but performs no controller-level access decision. |
| `src/main/java/com/hyrrapp/modules/user/dto/profile/FullProfileResponse.java` | Backend DTO | Personal response includes email, phone, birthdays, visibility, all résumé sections | `ProfileServiceImpl`, UI | Defective | Same broad DTO used for self and another-user fetch. |
| `src/main/java/com/hyrrapp/modules/company/entity/CompanyMember.java` | Backend/database | Membership, scoped role/status, title, department, work contacts, permissions, removal metadata | `User`, `Company`, `CompanyRole` | Verified | Unique user/company key and retained statuses support multi-company membership and soft lifecycle. |
| `src/main/java/com/hyrrapp/modules/company/entity/CompanyInvitation.java` | Backend/database | Pending invite token, email, company, role, expiry/status | Invitation service, company | Partial | Token uniqueness exists; token lifecycle security was not exhaustively reviewed. |
| `src/main/java/com/hyrrapp/modules/company/entity/CompanyRole.java` | Backend | Company roles OWNER, ADMIN, RECRUITER, HIRING_MANAGER, INTERVIEWER | Company membership and permission services | Verified | Scoped role values match intended company roles except ADMIN is platform role. |
| `src/main/java/com/hyrrapp/modules/company/entity/CompanyMemberStatus.java` | Backend | INVITED/PENDING/ACTIVE/INACTIVE/SUSPENDED/REMOVED/DELETED | Team/invitation services | Verified | Historical retention is supported by status model; actual purge flow has permanent delete route. |
| `src/main/java/com/hyrrapp/modules/superadmin/entity/Company.java` | Backend/database | Company identity, public/contact/legal data, branding logo, status/verification, counts | Company controllers, repositories | Partial | Company record combines public, operational, legal and internal/admin information. |
| `src/main/java/com/hyrrapp/modules/company/entity/Department.java` | Backend/database | Company-scoped department and leadership | Department service, members/users | Partial | Department management exists; assignment paths require deeper endpoint-by-endpoint verification. |
| `src/main/java/com/hyrrapp/modules/company/service/CompanyAccessPolicyService.java` and `.../impl/CompanyAccessPolicyServiceImpl.java` | Backend/security | Membership, active account/company, company-role and verification gates | Membership/company/user repositories | Partial | Strong central checks exist, but not every controller route visibly invokes them. |
| `src/main/java/com/hyrrapp/modules/company/service/CompanyInvitationService.java` | Backend | Invitation lifecycle contract | Membership, email and repositories | Partial | Invitations and accept/revoke/resend routes exist. |
| `src/main/java/com/hyrrapp/modules/company/service/CompanyOwnershipTransferService.java` | Backend | Ownership transfer service | Company membership and transfer records | Partial | Transfer flow exists; detailed last-owner behavior not fully traced. |
| `src/main/java/com/hyrrapp/modules/company/controller/CompanyManagementController.java` | Backend/API | Owner profile, memberships, team, roles, company profile, invitation, transfer routes | Company services and repositories | Partial | Route inventory below. Selected operations enforce membership; other protected paths need service-boundary review. |
| `src/main/java/com/hyrrapp/modules/company/controller/CompanyViewController.java` | Backend/API | Public company view/search/similar endpoints | Company/jobs/follow repositories | Defective | Fabricated fallback records, statistics, social links and verification values. |
| `src/main/java/com/hyrrapp/modules/company/dto/CompanyProfileResponse.java` | Backend DTO | Company profile projection | Public and private company controllers | Partial | Mixed-purpose DTO has internal counts/contact and public fields, though it is not entity serialization. |
| `src/main/java/com/hyrrapp/modules/company/dto/UpdateCompanyProfileRequest.java` | Backend DTO | Company-edit payload fields | Company management controller | Partial | Includes fields the observed update controller never applies (e.g. logo/banner/legal name/tagline/Instagram/YouTube/address). |
| `src/main/java/com/hyrrapp/modules/company/repository/CompanyMemberRepository.java` | Backend/database | User/company membership queries | CompanyMember | Partial | `findByUserId` returns all statuses; callers must filter. |
| `src/main/java/com/hyrrapp/modules/auth/repository/UserRepository.java` | Backend/database | Account lookup | Auth/profile services | Partial | Relevant integration; full query inventory not included. |

### Security, database, UI and tests

| File path | Layer | Responsibility / symbols | Dependencies | Status | Findings |
|---|---|---|---|---|---|
| `src/main/java/com/hyrrapp/config/SecurityConfig.java` | Security | JWT, stateless filter chain, route and method security | Auth filters, Spring Security | Partial | CSRF disabled; API appears stateless JWT. Route rules do not replace object-level authorization. |
| `src/main/resources/schema.sql` | Database | Base schema including core users/company/member/profile tables and billing tables | JPA mappings, startup/deployment config | Partial | Core tables found; execution lifecycle and production schema parity unknown. |
| `src/main/resources/db/manual/V*.sql` | Database | Manual incremental SQL; current files include verification, calendar, recommendation, billing | Schema evolution | Partial | No V1–V18 profile/company migration files in this directory; `V22_1` is verification RBAC, not general membership RBAC. |
| `src/main/resources/static/app/user/view-profile/view-profile.{html,js,css,api.js}` | Frontend | Current/other user profile view and API fallback routes | `/api/users/me`, `/api/profile`, follow APIs | Partial | API calls full profile endpoint; privacy filtering not observable client-side. |
| `src/main/resources/static/app/user/user-profile/user-profile.api.js` | Frontend | Profile fetch by ID/current user, connect and endorse requests | `/api/profile/user/{id}`, `/api/profile`, `/api/network/*` | Unknown | Some routes are not the canonical `ProfileController` mappings; actual page wiring needs additional verification. |
| `src/main/resources/static/app/user/view-company/view-company.{html,js,css,api.js}` | Frontend | Public company profile view | `/api/companies/public/**` | Partial | Exists; rendering route was not traced end-to-end. |
| `src/main/resources/static/app/company-owner/organization/company-profile/company-profile.{html,js,css,api.js}` | Frontend | Owner company profile editor and API wrapper | `/api/company/{id}/profile` | Defective | Script includes stub “saved successfully” flow and hard-coded defaults; API wrapper is not proof all edits persist. |
| `src/main/resources/static/app/company-owner/organization/team-invitations/*` | Frontend | Team and invitation management UI/API | Company team/invitation endpoints | Partial | API wrapper covers membership lifecycle calls. |
| `src/main/resources/static/app/company-owner/organization/departments/*` | Frontend | Department UI | Department API | Partial | UI exists; full validation/authorization flow not audited. |
| `src/main/resources/static/app/company-owner/organization/roles-permissions/*` | Frontend | Role configuration UI/API | Company role endpoints | Partial | Company IDs inferred from stored user state. |
| `src/main/resources/static/app/company-owner/layout/topbar/topbar.js` | Frontend | Owner topbar and account menu | topbar API, profile menu events | Partial | No company selector in rendered topbar. |
| `src/main/resources/static/app/company-owner/layout/topbar/topbar.api.js` | Frontend | Reads current user storage; placeholder search | local storage wrapper | Partial | Does not fetch memberships or select active company. |
| `src/main/resources/static/js/core/api-client.js` and `storage.js` | Shared | HTTP/auth token and local storage infrastructure | Static feature APIs | Unknown | Not fully reviewed. |
| `src/test/java/com/hyrrapp/modules/user/controller/UserControllerIntegrationTest.java` | Tests | Account profile endpoint integration tests | User controller | Partial | Does not establish privacy behavior for the separate profile controller. |
| `src/test/java/com/hyrrapp/modules/user/service/UserServiceTest.java` | Tests | Account profile service behavior | User service | Partial | No test evidence located for protected field or public-by-ID privacy in reviewed test listing. |
| `src/test/java/com/hyrrapp/modules/company/service/CompanyInvitationServiceTest.java` | Tests | Invitation behavior | Invitation service | Partial | Membership authorization testing also exists in company test package. |
| `src/test/java/com/hyrrapp/modules/company/service/CompanyRolePermissionAuthorizationTest.java` | Tests | Company-role permissions | Role/permission services | Partial | Indicates targeted authorization coverage; not proof all routes are covered. |
| `src/test/java/com/hyrrapp/modules/company/service/CompanyOwnershipTransferAuthorizationTest.java` | Tests | Ownership transfer authorization | Ownership service | Partial | Last-owner/concurrency behavior not established from filename alone. |

## 5. Individual Profile Audit

### Models and fields

`User` stores account name, first/last name, email, password, global role, account status, phone, bio, title, department, work location, timezone and employee ID (`auth/entity/User.java`). `UserProfile` is a one-to-one row keyed uniquely by `user_id` and stores location, headline, picture/cover URLs, phone, about, social/contact attributes, birthday components and privacy preferences. Additional career sections are modeled in dedicated user entities and included in `FullProfileResponse`.

This is a shared account/profile foundation, but overlapping attributes remain in both account and profile (name, phone, bio/headline/title, location). `ProfileServiceImpl` synchronizes some fields during profile updates, but there is no single canonical field owner evident across all service paths.

### API and data flow

`ProfileController` maps `/api/profile` and `/api/users/me/profile`. It provides current full profile GET; another-user GET at `/view/{userId}` and `/{userId}`; updates for header/about/contact/preferences/custom URL/causes/photo/cover; and add/delete operations for experience, education, certifications, projects, skills, volunteer work, honors, publications, patents, test scores, courses, organizations and career breaks. Controllers call `ProfileService` with the authenticated username for writes. The canonical frontend fetcher is `view-profile.api.js`, with compatibility fallback routes.

`ProfileServiceImpl.getFullProfileByUserId` loads the target user/profile and calls the same `buildFullProfileResponse` used for self. No `publicVisibility` conditional was found in the method. The DTO includes email, phone, birthday, all résumé sections and the visibility flag. This is a **confirmed privacy defect for any authenticated caller who can request another user ID**; the endpoint is not anonymous according to the broad security rule, which limits exposure but does not satisfy private-by-default semantics.

### Privacy and user editing

Personal profile defaults in `UserProfile` set `publicVisibility`, `shareUpdates`, and `recruiterSignal` true. Preferences can update all three. There is no evidence in inspected service code that these values gate by-ID reads or redact individual fields. Profile photo and cover photo endpoints accept URL strings in JSON; no upload/storage pipeline is connected in `ProfileController`.

Account update API `/api/users/me` also updates account email, name, phone, bio, title, department, location, timezone and employee ID. DTO-to-entity mapping is explicit in `UserServiceImpl`, reducing mass-assignment risk for that route, but synchronization with `UserProfile` is not uniformly demonstrated.

### Role behavior

The inspected personal profile controller is shared and has no role-specific profile controller. Global roles include USER, ADMIN, SUPER_ADMIN, MODERATOR, COMPANY_OWNER, COMPANY_ADMIN, RECRUITER, HIRING_MANAGER and INTERVIEWER. The six requested recruitment roles can therefore authenticate against the same profile API, but role-specific fields or profile variants were not found.

## 6. Company Profile Audit

`Company` is a separate entity/table with name/domain, website/logo, industry/size, contact information, address, description, legal identity, social links, verification/status, admin notes, counters and hiring fields. Publicly safe fields and internal/legal/admin fields coexist in one entity; controllers construct DTOs rather than serializing the entity directly.

`GET /api/companies/public/{companyId}`, `/name/{companyName}`, `/search`, and `/similar` build `CompanyProfileResponse`. The implementation substitutes fallback companies when IDs/names are absent, returns hard-coded company identity/contact/social data, reports `VERIFIED`, and substitutes nonzero job/application/interview counts when database values are zero. The search endpoint returns fake sample companies when no results exist. This is confirmed mock/fallback behavior and makes the “public” API unsuitable as authoritative published company data. There is no publication-state gate shown in this controller.

Private company management exposes GET/PUT `/api/company/{companyId}/profile`. The GET requires active membership, then constructs a response from company data and actual counts. The PUT applies membership plus OWNER/ADMIN role checks, then updates a subset of request fields: name, industry, size, website, email, phone, description, LinkedIn, Twitter, city/state/country. The DTO advertises additional fields such as legal name, tagline, founded year, company type, address, Instagram, YouTube, logo and banner that are not applied in this handler. Therefore the company editor is partial even when its API is called.

Branding assets, multiple company locations, a canonical public publication workflow and a career-page entity/model were not verified. A static owner editor has career portal and branding UI, but its code includes hard-coded presentation content and toast-only save behavior. Company verification workflows do exist, but verification approval is not equivalent to public profile publication in the inspected public view controller.

## 7. User-Company Relationship and RBAC

1. Authenticated account: `auth.entity.User`, table `users`.
2. Personal profile: separate `user_profiles` one-to-one table; several fields also remain on `users`.
3. Company entity: `superadmin.entity.Company`, table `companies`.
4. Company relation: `company_members` join entity linking users and companies.
5. Not a company ID on `User`; JPA `User.companyMembers` and membership entity provide the relation.
6. Multiple companies are structurally supported: many-to-one user/company memberships and unique constraint only per pair.
7. Roles: global `User.role` and per-membership `CompanyMember.role` (`CompanyRole`).
8. Same user can hold different company roles because role is stored per membership.
9. Work title, department, phone, location and time zone are fields on `CompanyMember`; this supports company-specific professional details.
10. Owner is a `COMPANY_OWNER` membership role; transfer entity/service and routes exist.
11. Multiple owners are not prohibited by the schema; last-owner protections were not conclusively inspected.
12. Invitations are separate `CompanyInvitation` rows with email, role, token, status and expiration; acceptance route exists.
13. Member status enum includes invited, pending, active, inactive, suspended, removed and deleted. Team routes include soft removal, deleted list, restore and permanent deletion.
14. `User` has active/deleted fields; schema foreign keys for members cascade on user/company deletion. Deletion workflow semantics across dependent records were not fully traced.
15. `(user_id, company_id)` unique constraint prevents duplicate membership rows, including historical rejoining unless the old row is reused or deleted.
16. `CompanyAccessPolicyServiceImpl` filters for ACTIVE memberships and allows platform ADMIN/SUPER_ADMIN bypass.

**Company switcher: Partial/Missing.** `/api/company/my-memberships` lists active memberships for the authenticated account. The owner topbar does not render a switcher. Other UI code obtains `companyId` from local storage/user JSON, with some screens defaulting to ID 1; no unified selected-company context, membership refresh, permission refresh, or centralized cache invalidation was found in the inspected UI. This makes stale/incorrect company context a risk, while server-side membership checks remain the authorization boundary where invoked.

## 8. API Endpoint Inventory

| Method / route | Controller / DTO | Auth and scope evidence | Service/persistence flow | Frontend/tests |
|---|---|---|---|---|
| `GET /api/users/me` | `UserController.getCurrentUserProfile` → `UserResponse` | Authenticated via `SecurityConfig` | `UserService.getCurrentUserProfile` → `UserRepository` | Profile-related account UI; `UserControllerIntegrationTest` |
| `PUT /api/users/me` | `UserController.updateCurrentUserProfile` → `UpdateUserRequest` | Authenticated; current username determines target | Explicitly maps allowed fields, saves user | Shared API usage not fully mapped; tests in user module |
| `GET /api/profile` | `ProfileController.getFullProfile` → `FullProfileResponse` | Authenticated | `ProfileServiceImpl` loads user/profile and section repositories | `view-profile.api.js`; profile integration not confirmed |
| `GET /api/profile/view/{userId}` and `/{userId}` | `getProfileByUserId` → full DTO | Authenticated, no privacy check in service method | User/profile lookup and full DTO assembly | `view-profile.api.js`; no privacy test found in inspected list |
| `PUT /api/profile/{header-intro,about,contact-info,preferences,custom-url,causes}` | `ProfileController` + `ProfileRequests` | Authenticated; acts on principal | Explicit profile service methods and JPA repositories | Profile UI; individual form wiring only partially inspected |
| `POST/PUT/DELETE /api/profile/photo`, `/cover-photo` | `ProfileController` + URL DTOs | Authenticated | Stores supplied URL string | No upload/storage verification |
| `POST/DELETE /api/profile/{experiences,educations,certifications,projects,skills,volunteers,honors,publications,patents,test-scores,courses,organizations,career-breaks}` | `ProfileController` + nested DTOs | Authenticated; service keyed by principal email | Child-section repositories | Profile UI; coverage not established |
| `GET /api/company/my-memberships` | `CompanyManagementController` → `TeamMemberResponse` | Authenticated; filters ACTIVE | Membership repository by user | Owner/team UI wrappers; no topbar switcher |
| `GET /api/company/{id}/profile` | Company management controller → `CompanyProfileResponse` | Authenticated and `enforceCompanyMembership` | Company, job/app/interview/member count repositories | Company profile API wrapper |
| `PUT /api/company/{id}/profile` | Same controller + `UpdateCompanyProfileRequest` | OWNER/ADMIN annotation and membership role check | Updates subset of Company fields and saves | API wrapper exists; visible UI save path is partly stubbed |
| `GET /api/companies/public/{id}`, `/name/{name}`, `/search`, `/similar` | `CompanyViewController` → `CompanyProfileResponse` | Public-facing controller; actual security matcher resolves to authenticated catch-all unless configured elsewhere | Company/job/follow repositories plus fallback builders | `view-company` UI; tests not found in reviewed company tests |
| `GET /api/company/{id}/team`, `/team/stats`, `/team/{memberId}` | Management controller; member DTOs | Role annotations; service receives current user | `CompanyTeamService` and membership repository | Owner team API; company tests present |
| `POST /api/company/{id}/team/invite`, `GET/DELETE/POST /invitations...` | Management controller; invitation DTOs | Role annotations; service gets current user | `CompanyInvitationService`, invitation/member/email repositories | Team invitation UI/API; `CompanyInvitationServiceTest` |
| `POST /api/company/{id}/ownership-transfer`, `/ownership-transfer/accept` | Management controller; ownership DTOs | Owner for initiation; authenticated accept | Ownership transfer service/entities | Ownership authorization tests found |
| `PUT/DELETE /api/company/{id}/team/{memberId}`, restore, permanent | Management controller | Role annotations and service actor | Company team service, membership repository | Team UI/API |
| `GET /api/company/{id}/verification/full`, `/documents` | Management controller | Controller shows `isAuthenticated()` only | Document service | Service-level authorization not confirmed in this audit; security finding is a validation requirement, not confirmed exploit |

Error payloads use `ApiResponse` and global exception/security handlers. Pagination is used in some unrelated activity routes, not in the core profile/public-company routes examined. Endpoint-specific rate limits were not traced.

## 9. Database and Entity Relationship Audit

`schema.sql` defines `users`, `companies`, `company_members`, `company_invitations`, `user_profiles`, and numerous profile child tables. `company_members` has non-null user/company/role/status fields, FKs with cascade deletion, an invited-by FK set null, and unique `(user_id, company_id)` plus user/company/role indexes. `user_profiles.user_id` is unique and references users with cascade delete. Company invitation token is unique in entity mapping and indexed; the schema includes company and inviter references.

JPA mappings and schema columns should be compared in a future schema consistency pass: `CompanyMember` contains many fields beyond the visible `company_members` table definition excerpt (e.g. department/title/phone/permissions/removal metadata). `schema.sql` may contain later ALTER statements or Hibernate may add fields depending on configuration; production parity was not verified. This is recorded as **Unknown**, not asserted as a migration defect.

Subscription rows are present in the same schema (including `billing_accounts` and `billing_subscriptions`); exact billing-owner and company link semantics were not inspected here. No subscription code or schema was changed.

## 10. Frontend Route and Component Inventory

The directly relevant static paths are listed in the inventory above. The UI has profile view pages, a public company view, a company-owner organization profile editor, team/invitation pages, department and role-permission pages, plus role-specific profile-menu fragments for owner/admin. There is no inspected frontend router registration comparable to a SPA router; pages are standalone HTML files under role folders.

The owner profile API wrapper calls `/api/company/{companyId}/profile`; `company-profile.js` reads a company ID from `hyrr_user` or `user` local storage and only binds company name/description when data returns. The visible script also includes local edit-modal behavior, inline HTML editing, hard-coded sample values, and toast-only save flows. Form validation, accessibility and responsive details were not exhaustively evaluated. `topbar.js` renders search, notifications and profile trigger but no organization selector.

## 11. Security and Privacy Findings

| ID | Severity | Affected users/routes | Evidence and impact | Remediation direction | Confidence |
|---|---|---|---|---|---|
| SEC-01 | High | Any authenticated user; `GET /api/profile/view/{userId}` and alias | `ProfileServiceImpl.getFullProfileByUserId` assembles `FullProfileResponse` without checking `publicVisibility`; response contains email, phone, birthday, and detailed career data. Private-profile intent is not enforced. | Apply server-side visibility/field projection and authorize self/admin exceptions; add cross-user privacy tests. | High |
| SEC-02 | Medium | Public company profile consumers; `/api/companies/public/**` | `CompanyViewController` builds fabricated fallback entities and defaults public fields, VERIFIED status and nonzero metrics; can misrepresent nonexistent or unconfigured companies. | Return not-found/empty results for missing records; derive fields from persisted approved/public data only. | High |
| SEC-03 | Medium | Company profile editors; `PUT /api/company/{id}/profile` | Request DTO includes logo/banner/legal/tagline/other social fields, but controller persists only a subset; users see apparent save success without data persistence through UI stub. | Align request/response contract, persist supported approved fields, and show API errors/success based on actual response. | High |
| SEC-04 | Medium (risk requiring validation) | Company verification documents; full/document routes | Controller annotations show authentication only on `/{companyId}/verification/full` and `/{companyId}/documents`; controller methods call document service without visible membership enforcement. Service internals not fully inspected, so unauthorized access is not confirmed. | Verify membership/document scope checks at service/repository boundary and add cross-company negative tests. | Medium |
| SEC-05 | Low | Company users; company context in owner UI | UI derives company IDs from stored JSON/local storage; some screens use ID 1 fallback. No unified switcher/context refresh found. Wrong/stale ID can cause errors or stale UI; backend checks should prevent access where enforced. | Centralize active-company selection from active membership API and clear dependent state on change; keep backend checks authoritative. | High |
| SEC-06 | Low | Personal profile users; photo/cover endpoints | Photo endpoints accept arbitrary URL string rather than managed upload; storage ownership/content validation not present in these routes. Risks include broken/malicious external assets and inconsistent privacy. | Decide managed asset policy; validate URL schemes/hosts or use authorized upload and private media handling. | Medium |

No confirmed XSS, CSRF exploit, CORS weakness, sensitive logging leak, or upload traversal vulnerability is asserted based on this targeted pass. CSRF is disabled in stateless security configuration; actual JWT transport and origin constraints require config/runtime review.

## 12. Functional Completeness Matrix

| Feature | Backend | UI | API integration | Authorization | Tests | Evidence / gap |
|---|---|---|---|---|---|---|
| Shared personal profile | Verified | Partial | Partial | Partial | Partial | `UserProfile` unique one-to-one; overlapping user/profile attributes remain. |
| Personal profile editing | Partial | Partial | Partial | Verified for own-profile keying | Partial | Many endpoints exist; form wiring not exhaustively traced. |
| Private-by-default profile | Defective | Partial | Partial | Defective for by-ID reads | Missing evidence | Visibility flag exists but not applied by `getFullProfileByUserId`; default flag is true. |
| Role-specific personal profiles | Missing | Missing | Missing | Not Applicable | Unknown | Shared controller/DTO; no role-specific profile variants found in targeted search. |
| Multiple company memberships | Verified | Partial | Verified | Partial | Partial | Join entity and active membership list; UI lacks switcher. |
| Company-scoped roles/details | Verified | Partial | Partial | Partial | Partial | Membership stores role/title/department/phone/location/time zone. |
| Company switcher | Partial | Missing | Partial | Verified only where policy invoked | Missing evidence | Membership endpoint exists; topbar lacks selector; local storage context used. |
| Company profile read/edit | Partial | Partial | Partial | Partial | Missing evidence | Private endpoints and UI exist; update payload partly ignored. |
| Public company profile | Defective | Partial | Partial | Unknown | Missing evidence | Mock fallbacks and fabricated metrics/status. |
| Company branding assets | Partial | Partial | Partial | Unknown | Missing evidence | logo field exists; banner in DTO/UI only, no managed asset path verified. |
| Company locations/social links | Partial | Partial | Partial | Partial | Missing evidence | Basic location/social fields exist; DTO/controller mismatch. |
| Membership invitations/lifecycle | Partial | Partial | Partial | Partial | Partial | Invitation and status models/routes/tests exist; detailed edge cases unverified. |
| Ownership transfer | Partial | Partial | Partial | Partial | Partial | Service/routes/tests exist; last-owner guarantees not confirmed. |
| Company publication/verification | Partial | Partial | Partial | Partial | Partial | Verification system exists; public profile publication gate not established. |
| Subscription integration | Unknown | Unknown | Unknown | Unknown | Unknown | Billing schema/modules exist; not inspected in scope beyond relationship mention. |

## 13. Test Coverage and Verification Results

Test files discovered include user profile/account tests (`UserControllerIntegrationTest`, `UserServiceTest`, `ProfileCompletionServiceTest`, `UserProfileFollowIntegrationTest`) and company invitation, team authorization, ownership transfer, verification, and document-scope tests. Exact assertions were only spot-inspected by filenames for several tests; filename presence is not treated as behavior coverage.

| Scenario | Assessment |
|---|---|
| Own profile view/update | Partial test presence; no runtime result. |
| Other-user private profile access | No relevant test identified in inspected listing; major gap. |
| Public company field filtering | No dedicated public DTO/privacy test found. |
| Company A/B isolation | Company/document scope test names exist; all endpoint coverage unknown. |
| Multiple memberships / different roles per company | Schema supports; test coverage not established. |
| Suspended/removed membership | Status model and service filtering found; end-to-end test coverage unknown. |
| Role escalation / ownership transfer | Targeted authorization tests exist; full coverage unknown. |
| Asset security / switcher state/cache invalidation | Not found in reviewed test listing. |
| Subscription entitlements | Not evaluated. |

**Commands executed:** read-only file listing and targeted searches (`rg --files`, `rg -n`) and PowerShell `Get-Content`. No `mvn test`, database command, or frontend test command was run. This avoids claiming runtime verification and avoids test side effects in a repository with extensive pre-existing modifications. No dependencies were installed.

## 14. Existing Versus Intended Architecture Gap Analysis

| Intended decision | Current evidence | Gap/status |
|---|---|---|
| One account and shared personal profile | `User` plus unique one-to-one `UserProfile` | Partial: duplicate profile attributes can diverge. |
| Multiple companies per user | `CompanyMember` join entity and unique pair constraint | Verified structurally and supported by membership listing. |
| Company switcher | Membership list endpoint, no owner topbar switch UI | Missing in inspected owner shell; other role UI not fully verified. |
| Different role per company | Role on each membership | Verified structurally. |
| Company-specific professional data | title/department/contact/location on membership | Verified structurally; UI/API editing coverage uncertain. |
| Private individual profiles | Visibility setting exists | Defective: profile-by-ID does not apply it. |
| Public company approved information | Public DTO exists | Defective: fallback/mock values and no observed publication filter. |
| Platform and company-scoped RBAC | global `Role` plus `CompanyRole` | Partial: central enforcement exists but endpoint coverage is uneven in inspected routes. |
| Membership lifecycle and ownership | statuses, invites, removals/restores, transfer service/routes | Partial: implementation exists; all invariants not confirmed. |
| Subscription integration | billing tables and module exist | Unknown from this audit; do not duplicate or redesign. |

## 15. Prioritized Issue Register

| ID | Priority | Description and evidence | Affected files | Impact / dependencies | Next investigation or remediation direction |
|---|---|---|---|---|---|
| P-01 | P1 / High | Public-by-ID profile uses the full response and does not enforce `publicVisibility` (`ProfileServiceImpl.getFullProfileByUserId`). | ProfileServiceImpl, ProfileController, FullProfileResponse | Personal data exposure; depends on privacy policy and account exceptions. | Define public projection/authorization and test anonymous/authenticated/self/other cases. |
| P-02 | P1 / High | Public company endpoint synthesizes records and hard-coded claims when records/data are absent. | CompanyViewController, CompanyProfileResponse | Misleading company identity, verification and metrics; affects public jobs/company links. | Remove fake fallback behavior and define publication eligibility and public field allowlist. |
| P-03 | P2 / Medium | Company profile request accepts fields not saved by controller; UI has toast-only save paths. | CompanyManagementController, UpdateCompanyProfileRequest, company-profile.js | Lost edits and false success; depends on company field ownership/publication policy. | Reconcile contract/UI and verify persisted response after updates. |
| P-04 | P2 / Medium | Some company verification/document controller routes expose no visible membership enforcement at method boundary. | CompanyManagementController; document service/repository | Potential cross-company access if service does not guard; security review required. | Trace service internals and run negative integration tests per role and company. |
| P-05 | P2 / Medium | Active company context is inconsistent and sometimes falls back to ID 1; no unified switcher in owner topbar. | owner topbar/sidebar, profile and team UI API modules | Stale context, confusing navigation, potential unsafe requests (backend must reject). | Establish selected-company source from memberships; invalidate state on switch. |
| P-06 | P3 / Low | Personal photo endpoints store caller-provided URL strings; no managed upload/privacy pipeline evidenced. | ProfileController, ProfileServiceImpl, UserProfile | Reliability, external tracking and asset privacy uncertainty. | Decide asset policy and validate/update flow. |
| P-07 | P3 / Low | Profile attributes duplicated across account and profile records. | User.java, UserProfile.java, UserServiceImpl, ProfileServiceImpl | Divergent personal details and unclear data ownership. | Define canonical ownership and consistency/migration needs before changes. |
| P-08 | P3 / Low | JPA/schema parity and core schema lifecycle are uncertain. | CompanyMember.java, Company.java, schema.sql, application config | Deployment drift risk; not confirmed as an existing defect. | Compare full entity mappings with deployed schema and startup settings. |

## 16. Recommended Implementation Phases

These are future planning recommendations only; no implementation was started.

1. **Security blockers:** establish the private-profile policy and implement/test field-level public projections; audit every company/document endpoint for active membership and company ownership scope; test cross-company reads and writes.
2. **Data model and migration concerns:** choose canonical ownership for duplicate user/profile values; compare JPA mappings against authoritative production schema; decide publication state and public fields without changing billing/subscription models.
3. **Backend/API gaps:** replace fake public company response fallbacks with persisted approved records; align company profile request, response and persistence fields; review status and ownership invariants.
4. **Frontend/UI gaps:** wire company editor controls to persisted endpoints and real success/error states; implement membership-backed company selection and clear stale context; ensure user profile privacy settings are understandable and reflected in rendered data.
5. **Integration and regression verification:** verify job/application/company references and billing owner linkage without duplicating subscription functionality; add controller/service integration coverage for role matrix, multi-company isolation, lifecycle, privacy, assets and UI context.

## 17. Unresolved Questions and Assumptions

- Is `schema.sql` the authoritative production schema, a bootstrap schema, or only a local schema initializer? How are manual SQL scripts applied?
- Which field store is canonical for name, phone, headline/title, bio and location?
- Should profile visibility be public, authenticated-network-only, recruiter-only, or selectively field-based? Intended context says private by default, but current entity default is true.
- Which company states qualify for public publication? Verification status and publication consent appear distinct but no publication state was confirmed.
- Are logos/banners stored externally, and what are the authorization and validation rules?
- Does each owner/admin endpoint call a service-level access check when one is absent from controller annotations? The verification document services need a specific follow-up audit.
- Can companies have multiple owners, and what exact invariant protects the last active owner under concurrent transfer/removal?
- Are invitations allowed to rejoin an existing removed membership given the unique `(user_id, company_id)` key?
- How does billing ownership map to a company/user, and are seat limits enforced for invitations? Not assessed here.
- Does frontend role/profile routing include additional profile files outside the specific discovered paths? Static inventory was targeted, not an exhaustive browser route walk.

## 18. Appendix

### Search terms used

`Profile`, `UserProfile`, `User`, `Company`, `CompanyProfile`, `CompanyMember`, `CompanyInvitation`, `CompanyRole`, `Department`, `role`, `permission`, `publicVisibility`, `companyId`, `activeCompany`, `switchCompany`, `company-switch`, `organization-selector`, `logo`, `banner`, `career`, `ownership-transfer`, `my-memberships`.

### Directories inspected

- `src/main/java/com/hyrrapp/modules/auth/`
- `src/main/java/com/hyrrapp/modules/user/`
- `src/main/java/com/hyrrapp/modules/company/` (targeted domain/controller/service/repository/security paths)
- `src/main/java/com/hyrrapp/modules/superadmin/entity/` and relevant repository references
- `src/main/java/com/hyrrapp/config/`
- `src/main/resources/schema.sql`
- `src/main/resources/db/manual/` (filenames and relevant schema matches)
- `src/main/resources/static/app/user/` profile/company views
- `src/main/resources/static/app/company-owner/organization/` profile/team/department/roles and topbar
- `src/test/java/com/hyrrapp/modules/user/` and `.../company/` (file inventory and targeted tests)

### Exclusions and limitations

- No credentials or `.env` contents were displayed or included.
- No database connection, writes, migrations, builds, tests, formatters, or dependency installation were performed.
- No browser or runtime inspection was performed.
- Subscription module internals and unrelated recruitment workflows were not audited; subscription schema presence is noted only.
- Many large company verification workflows are only relevant as direct company-profile security dependencies and were not exhaustively audited.

### Glossary

- **Global role:** `auth.entity.Role`, assigned on the account.
- **Company role:** `company.entity.CompanyRole`, assigned on a particular `CompanyMember` row.
- **Membership:** user-company association, status and company-scoped attributes stored in `company_members`.
- **Public company view:** `CompanyViewController` routes under `/api/companies/public`; current behavior includes mock fallback data.
