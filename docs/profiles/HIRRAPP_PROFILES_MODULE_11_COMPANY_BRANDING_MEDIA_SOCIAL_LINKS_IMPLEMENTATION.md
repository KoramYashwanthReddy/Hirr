# HIRRAPP — PROFILES PLATFORM MODULE 11 IMPLEMENTATION REPORT

## Company Branding, Logo, Cover Banner, Media and Social Links Management

### End-to-End Backend, Database, Secure File Storage, REST APIs, Existing UI Reconciliation, Authorization & Verification

---

## 1. Executive Summary

This report documents the end-to-end implementation of **Module 11: Company Branding, Logo, Cover Banner, Media and Social Links Management** for the HirrApp recruitment and profiles platform.

Module 11 delivers a unified, enterprise-grade branding and digital presence management system for registered companies in HirrApp. Prior to this implementation, the Company Owner profile interface contained disconnected upload buttons (`.co-btn-edit-cover`, `.co-logo-edit-badge`), mock swatches that did not persist, fake modal save operations, and placeholder media gallery items. Furthermore, branding mutations were not protected by scoped membership role authorization or path-traversal prevention.

Through this module:
1. **Canonical Organization Entity Extended**: Added persistent primary and secondary brand color accents (`primary_brand_color`, `secondary_brand_color`) and full official social network fields (`social_facebook`, `social_github`, `social_linkedin`, etc.) directly on the canonical `companies` entity without duplicating profile tables.
2. **Company Media Gallery Entity & Repository**: Created `CompanyMedia` and `CompanyMediaRepository` with automated display ordering, active publication status flags, MIME type records, and file size metadata.
3. **Atomic & Secure File Storage**: Implemented `CompanyBrandingStorageService` and `LocalFileSystemCompanyBrandingStorageService` utilizing atomic write operations via temporary files, path traversal prevention (`resolveAndValidate`), magic-byte content validation for raster images (JPEG, PNG, WEBP, GIF), safe filename sanitization, and automatic replacement cleanup to prevent orphaned files.
4. **REST APIs & Scoped Authorization**: Added `CompanyBrandingController` providing endpoints for logo upload/deletion, cover banner upload/deletion, brand color palette updates, social link validation, and gallery media management. Strict company-scoped tenant isolation verifies active `COMPANY_OWNER` or `COMPANY_ADMIN` membership while rejecting cross-tenant tampering.
5. **UI Reconciliation**: Reconciled `company-profile.html`, `company-profile.api.js`, and `company-profile.js` in `src/main/resources/static/app/company-owner/organization/company-profile/` strictly adhering to the 4-file directory rule. Replaced all toast-only save mockups with real multipart file upload hooks, dynamic color syncing, real-time media gallery rendering with deletion controls, and live cache-busted previews.
6. **Testing & Integrity**: Automated comprehensive test suite in `CompanyBrandingAndMediaManagementTest` (12 tests, 100% pass) and executed regression tests against `CanonicalCompanyProfileManagementTest` (8 tests, 100% pass) with 0 regressions.

---

## 2. Existing Architecture Discovered

During Part One codebase audit, the following architectural elements were verified:
- **Canonical Company Entity**: `com.hyrrapp.modules.superadmin.entity.Company` serves as the authoritative organization entity. It previously had basic columns (`logoUrl`, `bannerUrl`, `tagline`, `socialLinkedin`, `socialTwitter`, `socialInstagram`, `socialYoutube`), but lacked brand color attributes and Facebook handle support.
- **Company Membership & Tenant Isolation**: `CompanyMember` maps `user_id` and `company_id` with `CompanyRole` (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`) and `CompanyMemberStatus` (`ACTIVE`, `PENDING`, `REMOVED`).
- **File Storage Baseline**: In Module 08, `LocalFileSystemProfileDocumentStorageService` was created for candidate resumes. Company branding required an equivalent dedicated service isolating organization assets under configurable storage directories (`${hyrrapp.company.branding.storage-dir:data/company-branding}`) with public streaming capability.
- **Frontend Architecture**: The company owner organization profile UI is located at `src/main/resources/static/app/company-owner/organization/company-profile/` containing exactly four primary files: `company-profile.html`, `company-profile.css`, `company-profile.js`, and `company-profile.api.js`.

---

## 3. Existing Branding UI Inventory

| UI Element / Tab | Selector / Element ID | Initial State Discovered | Defect / Limitation | Reconciled Implementation |
|---|---|---|---|---|
| **Hero Cover Photo** | `.co-btn-edit-cover` | Hardcoded button with svg icon | Click opened nothing; no file upload input existed | Dynamically attached hidden file input; validates max 10MB; uploads via `POST /api/company/{id}/branding/banner`; live cache-busted preview |
| **Hero Company Logo** | `.co-logo-edit-badge`, `.co-btn-ctrl-outline` ("Change Logo") | SVG badge over logo box | No upload action; clicking triggered nothing | Dynamically attached file input; validates max 5MB; uploads via `POST /api/company/{id}/branding/logo`; updates both hero box and mini swatches |
| **Brand Swatches (Tab 1 & 3)** | `#swatch-primary`, `#val-primary-color`, `#swatch-secondary`, `#val-secondary-color` | Hardcoded `#2563EB` and `#0F172A` | Clicking edit opened a modal whose save handler fell through to an empty `else` block (toast-only) | Connected to `PUT /api/company/{id}/branding`; bi-directional color-picker/hex synchronization; persisted in database |
| **Official Social Links (Tab 5)** | `#val-social-linkedin`, `#val-social-x`, `#val-social-github`, `#val-social-glassdoor` | Hardcoded links | Save modal only supported partial fields; GitHub and Facebook were omitted; no scheme validation | Full social link management (LinkedIn, X/Twitter, GitHub, Instagram, YouTube, Facebook, Website) with HTTP/HTTPS scheme enforcement |
| **Media Gallery (Tab 6)** | `#co-btn-upload-media`, `.co-media-grid-3` | 3 hardcoded static Unsplash photos | Upload modal asked for URL text instead of file; save did not persist to any API; no delete capability | Connected to `POST /api/company/{id}/media` with multipart file upload, caption, auto-ordering, real gallery rendering, and deletion |

---

## 4. Existing Defects Identified & Corrected

1. **Placeholder Save Fallthrough**: In `company-profile.js`, `handleSaveModal()` had no branch for `palette`, falling through to an empty session toast (`showToast('Section settings updated in current session!')`) without sending any HTTP request.
2. **Missing Logo & Banner Upload Controls**: In `company-profile.html`, buttons for changing cover photos and logos existed visually, but lacked corresponding `<input type="file">` elements and multipart API calls.
3. **Missing GitHub & Facebook Handling**: In `CompanyProfileServiceImpl.java`, the profile update method handled `linkedinUrl`, `twitterUrl`, `instagramUrl`, and `youtubeUrl`, but completely ignored `githubUrl` and `facebookUrl`.
4. **No Media Gallery Persistence**: Company media gallery photos were static HTML mockups. There was no database entity, repository, or service to store and manage office/workplace images.
5. **Unvalidated Social URLs**: URLs were accepted without scheme validation, exposing potential risks to unsafe `javascript:` or `data:` schemes.

---

## 5. Canonical Branding Data-Model Decisions

- **Single Source of Truth**: Preserved `com.hyrrapp.modules.superadmin.entity.Company` as the canonical organization entity.
- **Brand Colors on Company**: Added `primary_brand_color VARCHAR(20)` and `secondary_brand_color VARCHAR(20)` with defaults (`#2563EB` and `#0F172A`) to avoid creating unnecessary 1-to-1 tables.
- **Dedicated Gallery Entity**: Created `CompanyMedia` (`company_media` table) for workplace, office, and team culture photographs with `company_id`, `media_type`, `storage_reference`, `url`, `mime_type`, `file_size`, `display_order`, and `is_published`.

---

## 6. Files Created

1. `src/main/resources/db/manual/V62_4__company_branding_and_media_gallery.sql`: Migration script for branding palette columns and `company_media` table.
2. `src/main/java/com/hyrrapp/modules/company/entity/CompanyMedia.java`: JPA entity for company media items.
3. `src/main/java/com/hyrrapp/modules/company/repository/CompanyMediaRepository.java`: Data repository for company gallery items with order and visibility queries.
4. `src/main/java/com/hyrrapp/modules/company/dto/CompanyMediaResponse.java`: Response DTO for gallery assets.
5. `src/main/java/com/hyrrapp/modules/company/dto/BrandingAssetUploadResponse.java`: Response DTO for logo and banner uploads.
6. `src/main/java/com/hyrrapp/modules/company/dto/UpdateCompanyBrandingRequest.java`: Request DTO for updating branding palette, tagline, and official social links with validation annotations.
7. `src/main/java/com/hyrrapp/modules/company/service/CompanyBrandingStorageService.java`: File storage interface for branding assets.
8. `src/main/java/com/hyrrapp/modules/company/service/impl/LocalFileSystemCompanyBrandingStorageService.java`: Secure local filesystem storage implementation with magic-byte validation and atomic writes.
9. `src/main/java/com/hyrrapp/modules/company/service/CompanyBrandingService.java`: Service interface for branding and media business logic.
10. `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyBrandingServiceImpl.java`: Service implementation enforcing tenant isolation, role authorization, and storage lifecycle.
11. `src/main/java/com/hyrrapp/modules/company/controller/CompanyBrandingController.java`: REST controller providing branding and media endpoints.
12. `src/test/java/com/hyrrapp/modules/company/controller/CompanyBrandingAndMediaManagementTest.java`: 12 automated unit and integration tests.
13. `docs/profiles/HIRRAPP_PROFILES_MODULE_11_COMPANY_BRANDING_MEDIA_SOCIAL_LINKS_IMPLEMENTATION.md`: This comprehensive implementation report.

---

## 7. Files Modified

1. `src/main/java/com/hyrrapp/modules/superadmin/entity/Company.java`: Added `primaryBrandColor`, `secondaryBrandColor`, and `socialFacebook`.
2. `src/main/java/com/hyrrapp/modules/company/dto/CompanyProfileResponse.java`: Added `primaryBrandColor`, `secondaryBrandColor`, and `facebookUrl`.
3. `src/main/java/com/hyrrapp/modules/company/dto/UpdateCompanyProfileRequest.java`: Added `githubUrl`, `facebookUrl`, `primaryBrandColor`, and `secondaryBrandColor`.
4. `src/main/java/com/hyrrapp/modules/company/service/impl/CompanyProfileServiceImpl.java`: Mapped and persisted brand colors, GitHub, and Facebook.
5. `src/main/java/com/hyrrapp/modules/company/controller/CompanyViewController.java`: Mapped brand colors and Facebook in public company profile responses.
6. `src/main/java/com/hyrrapp/config/SecurityConfig.java`: Allowed public access to `/api/companies/public/**` and `/api/company/public/**`.
7. `src/main/resources/schema.sql`: Appended Module 11 DDL definitions (`company_media` table and branding columns).
8. `src/main/resources/static/app/company-owner/organization/company-profile/company-profile.api.js`: Extended with branding, logo, banner, and media API calls.
9. `src/main/resources/static/app/company-owner/organization/company-profile/company-profile.js`: Reconciled UI with real file uploads, live cache-busted previews, palette persistence, and gallery management.
10. `docs/profiles/README.md`: Updated directory index marking Module 11 as completed.

---

## 8. Database Migrations and Schema Changes

### Migration `V62_4__company_branding_and_media_gallery.sql`
```sql
-- 1. Company Brand Palette and Extended Social Links
ALTER TABLE companies ADD COLUMN IF NOT EXISTS primary_brand_color VARCHAR(20) DEFAULT '#2563EB';
ALTER TABLE companies ADD COLUMN IF NOT EXISTS secondary_brand_color VARCHAR(20) DEFAULT '#0F172A';
ALTER TABLE companies ADD COLUMN IF NOT EXISTS social_facebook VARCHAR(255);

-- 2. Company Media Gallery Table
CREATE TABLE IF NOT EXISTS company_media (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    caption VARCHAR(500),
    media_type VARCHAR(50) NOT NULL DEFAULT 'IMAGE',
    storage_reference VARCHAR(500) NOT NULL,
    url VARCHAR(1000) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    display_order INTEGER NOT NULL DEFAULT 0,
    is_published BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_media_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_company_media_company_id ON company_media (company_id);
CREATE INDEX IF NOT EXISTS idx_company_media_published ON company_media (company_id, is_published, display_order);
```

---

## 9. APIs Added and Configured

| HTTP Method | Route | Auth / Role | Description |
|---|---|---|---|
| `POST` | `/api/company/{companyId}/branding/logo` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Uploads and validates company logo (max 5MB) |
| `DELETE` | `/api/company/{companyId}/branding/logo` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Deletes company logo and cleans up storage |
| `POST` | `/api/company/{companyId}/branding/banner` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Uploads cover banner image (max 10MB) |
| `DELETE` | `/api/company/{companyId}/branding/banner` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Deletes cover banner and cleans up storage |
| `PUT` | `/api/company/{companyId}/branding` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Updates brand colors, tagline, and verified social links |
| `GET` | `/api/company/{companyId}/media` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Lists all company gallery media assets |
| `POST` | `/api/company/{companyId}/media` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Uploads new gallery photo with title and caption |
| `DELETE` | `/api/company/{companyId}/media/{mediaId}` | `COMPANY_OWNER`, `COMPANY_ADMIN` | Deletes company gallery item and file |
| `GET` | `/api/companies/public/{companyId}/media` | Public (PermitAll) | Lists published gallery media for public careers pages |
| `GET` | `/api/companies/public/assets/**` | Public (PermitAll) | Securely streams branding assets with caching headers |

---

## 10. Upload, Storage, and Security Implementation

- **Atomic Writes**: `LocalFileSystemCompanyBrandingStorageService` writes uploads to a `.tmp` file before performing an atomic move (`StandardCopyOption.ATOMIC_MOVE` falling back to `REPLACE_EXISTING`), guaranteeing that incomplete uploads never corrupt existing assets.
- **Path Traversal Protection**: `resolveAndValidate()` ensures all resolved file paths remain strictly within the normalized `basePath`. Attempts to use `..` or illegal characters are rejected with a `SecurityException`.
- **Magic-Byte Content Validation**:
  - JPEG: `FF D8 FF`
  - PNG: `89 50 4E 47 0D 0A 1A 0A`
  - GIF: `47 49 46 38`
  - WEBP: `52 49 46 46` ... `57 45 42 50`
  - Unsupported files (e.g., SVG with script payloads, HTML, executables) are explicitly rejected.
- **Old Asset Replacement Cleanup**: When a new logo or banner is uploaded, the service checks whether the previous URL was an internal asset (`/api/companies/public/assets/...`) and automatically deletes the previous file, preventing disk bloat.
- **Asset Delivery Security**: Public asset requests return `X-Content-Type-Options: nosniff` and `Cache-Control: public, max-age=86400`, preventing MIME-sniffing exploits.

---

## 11. Supported Formats and Size Restrictions

| Asset Category | Permitted Formats | Max File Size | Validation Mechanism |
|---|---|---|---|
| **Company Logo** | PNG, JPEG, WEBP, GIF | 5 MB | Magic-byte inspection & Content-Type |
| **Cover Banner** | PNG, JPEG, WEBP, GIF | 10 MB | Magic-byte inspection & Content-Type |
| **Gallery Media** | PNG, JPEG, WEBP, GIF | 8 MB | Magic-byte inspection & Content-Type |

---

## 12. Social Link Validation Rules

- URL Scheme: Strictly `http://` or `https://` via regex `^https?://[\w.-]+(:\d+)?(/.*)?$`.
- Unsafe Schemes: Explicitly rejects `javascript:`, `data:`, `file:`, `vbscript:`.
- Length: Maximum 255 characters.
- Frontend Escaping: All link texts and attributes sanitized via `escapeHtml()` to eliminate XSS risks.

---

## 13. Authorization and Tenant Isolation

```mermaid
flowchart TD
    Req[Branding Mutation Request] --> AuthCheck{Is Authenticated?}
    AuthCheck -- No --> 401[401 Unauthorized]
    AuthCheck -- Yes --> GlobalAdmin{Is Global Admin / SuperAdmin?}
    GlobalAdmin -- Yes --> Execute[Execute Branding Operation]
    GlobalAdmin -- No --> MemberCheck{Has Active Membership in Target Company?}
    MemberCheck -- No --> 403[403 Forbidden: Tenant Isolation]
    MemberCheck -- Yes --> RoleCheck{Role is OWNER or ADMIN?}
    RoleCheck -- No --> 403Role[403 Forbidden: Recruiter/Interviewer Cannot Edit Branding]
    RoleCheck -- Yes --> Execute
```

---

## 14. Existing UI Reconciliation Details

In `src/main/resources/static/app/company-owner/organization/company-profile/company-profile.js`:
- Dynamically managed hidden inputs `#co-file-input-cover` and `#co-file-input-logo` seamlessly integrate with the existing `.co-btn-edit-cover` and `.co-logo-edit-badge` buttons without modifying HTML structure.
- Modal edit trigger for `#co-btn-edit-palette` now captures real-time changes via color pickers and hex inputs, updating both Tab 3 and Tab 1 overview swatches upon save.
- Modal edit trigger for `#co-btn-upload-media` now renders an image file picker with title and caption, uploading directly via multipart `FormData`.
- Media gallery dynamically renders uploaded items with thumbnail preview, title, optional caption, and a trash icon for deletion with confirmation dialog.
- Fallback message cleanly informs the user when no gallery photos have been uploaded yet.

---

## 15. Tests Created and Verification Results

Automated test class: `src/test/java/com/hyrrapp/modules/company/controller/CompanyBrandingAndMediaManagementTest.java`

| Test Name | Verification Focus | Result |
|---|---|:---:|
| `testUploadLogoSuccess` | Valid PNG uploaded by company owner, stored on disk, logoUrl updated | Passed |
| `testUploadLogoReplacesOldAsset` | Replaces existing logo and deletes previous file from storage | Passed |
| `testDeleteLogoSuccess` | Deletes logo, sets logoUrl to null, cleans storage reference | Passed |
| `testUploadBannerSuccess` | Valid JPEG uploaded by owner, bannerUrl updated, response returned | Passed |
| `testUpdateBrandingAndSocialLinks` | Persists palette colors and all 7 social link platforms | Passed |
| `testUpdateBrandingRejectsInvalidHexColor` | Rejects non-hex color string (`blue`) with 400 Bad Request | Passed |
| `testUpdateBrandingRejectsUnsafeUrls` | Rejects `javascript:alert(1)` with 400 Bad Request | Passed |
| `testUploadCompanyMedia` | Multipart upload creates `CompanyMedia` with display order | Passed |
| `testDeleteCompanyMedia` | Deletes media record from database and removes file from disk | Passed |
| `testTenantIsolationRejection` | User from Company B attempting to update Company A logo is rejected with 403 | Passed |
| `testRoleAuthorizationRejectionForRecruiter` | Company member with role `RECRUITER` rejected with 403 | Passed |
| `testPublicAssetStreaming` | Returns image binary with `nosniff`, `Cache-Control`, and `image/png` | Passed |

### Maven Execution Output Summary
```
[INFO] Running com.hyrrapp.modules.company.controller.CompanyBrandingAndMediaManagementTest
[INFO] Tests run: 12, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 7.089 s
[INFO] BUILD SUCCESS
```

### Regression Test Suite
```
[INFO] Running com.hyrrapp.modules.company.controller.CanonicalCompanyProfileManagementTest
[INFO] Tests run: 8, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 6.833 s
[INFO] BUILD SUCCESS
```

---

## 16. Security Findings and Resolutions

| Security Area | Potential Vulnerability | Implemented Resolution |
|---|---|---|
| **Path Traversal** | Malicious filenames containing `../../` | Strict `resolveAndValidate()` checks resolving against `basePath` |
| **Malicious File Upload** | Executables or SVG containing embedded scripts | Magic-byte signature checking permits only valid raster image headers (PNG, JPEG, WEBP, GIF) |
| **IDOR / Cross-Tenant Tampering** | Changing companyId in request URL | Scoped check against authenticated user's `CompanyMember` record |
| **Privilege Escalation** | Recruiters modifying company branding | Enforced check requiring `COMPANY_OWNER` or `COMPANY_ADMIN` |
| **XSS via Social URLs** | `javascript:...` links in profile cards | Strict URL regex rejecting non-HTTP/HTTPS protocols and HTML escaping |

---

## 17. Acceptance Criteria Checklist

- [x] Existing canonical company entity is reused without duplicate tables.
- [x] Storage infrastructure with atomic writes and directory sharding implemented.
- [x] Logo upload, replacement, deletion, and retrieval verified.
- [x] Cover banner upload, replacement, deletion, and retrieval verified.
- [x] Social links management for all platforms (LinkedIn, Twitter/X, GitHub, Instagram, YouTube, Facebook, Website) implemented with server validation.
- [x] Company media gallery model, endpoints, and storage implemented.
- [x] Brand color palette persisted and reflected across UI tabs.
- [x] Company-scoped authorization (`COMPANY_OWNER`, `COMPANY_ADMIN`) and tenant isolation enforced.
- [x] Cross-company asset tampering rejected.
- [x] Existing UI in `company-owner/organization/company-profile/` reconciled.
- [x] All 4-file folder rules strictly maintained.
- [x] 12 new automated tests pass with 0 failures.
- [x] Zero regressions against existing company tests.
- [x] Documentation placed in `docs/profiles/`.

---

## 18. Recommended Next Step

**Module 12: Public Company Profile, Employer Branding and Company Careers Page System**
- Integrate persisted branding assets, verified social links, and media gallery photos into the public careers portal (`/careers/{companyDomain}`).
- Implement employer branding storytelling, open positions indexing, and public talent attraction workflows.
