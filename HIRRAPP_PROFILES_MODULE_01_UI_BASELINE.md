# HIRRAPP — PROFILES PLATFORM MODULE 01 UI BASELINE
## CURRENT APPLICATION DESIGN SYSTEM, VISUAL CONVENTIONS, AND REUSE SPECIFICATIONS

**Date:** 2026-10-19  
**Repository:** `careertrack-backend`  
**Purpose:** Establish the authoritative design baseline from the actual HirrApp codebase. All future profile pages, editing forms, and role workspaces across Modules 20–25 must strictly adhere to these verified visual rules, layout structures, and design tokens without introducing third-party CSS frameworks.

---

## 1. DESIGN PHILOSOPHY & VISUAL IDENTITY

HirrApp uses a clean, modern, enterprise SaaS aesthetic. It features a dual-theme design (Default Light SaaS theme with full Dark Mode support), crisp typography, subtle border lines, controlled card elevations, and purposeful accent colors.

**Design System Directives:**
1. **Preserve Native Architecture:** Pure Vanilla CSS and semantic HTML5. No Tailwind, Bootstrap, React, or Vue is permitted.
2. **Reusability Over Duplication:** Consume tokens declared in `/css/variables.css` and shared layouts.
3. **Enterprise Tone:** Avoid flashy animations or generic social-network styling. Profiles must reflect professional enterprise recruitment and career development.

---

## 2. VERIFIED DESIGN TOKENS & CSS VARIABLES

All styles derive from the central token repository: `src/main/resources/static/css/variables.css`.

### 2.1 Color Tokens (Light & Dark Themes)

```css
:root {
    /* Backgrounds & Surfaces */
    --color-bg: #F4F2EE;               /* Canvas neutral gray */
    --color-bg-alt: #F1F5F9;           /* Secondary container */
    --color-surface: #FFFFFF;          /* Card and modal surface */
    --color-surface-hover: #F8FAFC;    /* List and row hover state */

    /* Borders & Dividers */
    --color-border: #E2E8F0;           /* Standard structural border */
    --color-border-subtle: #EDF2F7;    /* Inner row dividers */
    --color-border-focus: #2563EB;     /* Focused input outline */

    /* Typography Colors */
    --color-text-primary: #0F172A;     /* Primary headings and bold labels */
    --color-text-secondary: #475569;   /* Body text, sub-labels */
    --color-text-muted: #64748B;       /* Timestamps, metadata, hints */

    /* Brand Primary (Royal Blue) */
    --color-primary: #2563EB;          /* Primary buttons, active tabs */
    --color-primary-hover: #1D4ED8;    /* Primary hover state */
    --color-primary-light: #EFF6FF;    /* Selected badge / soft pill background */
    --color-primary-border: #BFDBFE;   /* Pill border */

    /* Semantic Accent Colors */
    --color-accent-teal: #10B981;      /* Verified badges, success states */
    --color-accent-purple: #8B5CF6;    /* Premium features, AI badges */
    --color-accent-amber: #F59E0B;     /* Warnings, pending verification */
    --color-accent-rose: #EF4444;      /* Destructive actions, errors */
}

/* Dark Theme Palette Override (applied via [data-theme="dark"] or html.dark-theme) */
[data-theme="dark"], html.dark-theme, body.dark-theme {
    --color-bg: #12171B;
    --color-bg-alt: #1D2226;
    --color-surface: #1D2226;
    --color-surface-hover: #293138;

    --color-border: #38434D;
    --color-border-subtle: #2D3741;
    --color-border-focus: #70B5F9;

    --color-text-primary: rgba(255, 255, 255, 0.9);
    --color-text-secondary: rgba(255, 255, 255, 0.7);
    --color-text-muted: rgba(255, 255, 255, 0.5);

    --color-primary: #70B5F9;
    --color-primary-hover: #459DF7;
    --color-primary-light: rgba(112, 181, 249, 0.15);
    --color-primary-border: #38434D;
}
```

### 2.2 Typography Scale
- **Font Stack:** `-apple-system, BlinkMacSystemFont, "Inter", "Segoe UI", Roboto, Helvetica, Arial, sans-serif`
- **Monospace Stack:** `ui-monospace, SFMono-Regular, Menlo, Monaco, Consolas, monospace`
- **Scale:**
  - Page Title / Hero Name: `22px – 24px`, font-weight `700`, line-height `1.2`
  - Section Card Title: `16px – 18px`, font-weight `600`, line-height `1.3`
  - Item Title (Job/School): `14px – 15px`, font-weight `600`
  - Standard Body: `13px – 14px`, font-weight `400`, line-height `1.5`
  - Metadata & Badges: `11px – 12px`, font-weight `500`

### 2.3 Radii & Elevation Scale
- **Border Radii:**
  - Small (`--radius-sm`): `6px` (Form inputs, pill badges, icon buttons)
  - Medium (`--radius-md`): `10px` (Action buttons, small cards, tooltips)
  - Large (`--radius-lg`): `16px` (Main section cards, modal dialogues)
  - Full (`--radius-full`): `9999px` (Avatars, status pills, circular action chips)
- **Shadows:**
  - Card Default (`--shadow-sm`): `0 1px 3px 0 rgba(0, 0, 0, 0.05)`
  - Card Hover / Dropdown (`--shadow-md`): `0 4px 12px 0 rgba(0, 0, 0, 0.05)`
  - Modal / Pop-over (`--shadow-lg`): `0 12px 32px -4px rgba(0, 0, 0, 0.08), 0 4px 12px -2px rgba(0, 0, 0, 0.04)`

---

## 3. LAYOUT & STRUCTURAL ARCHITECTURE

### 3.1 Page Shell Dimensions
- **Max Content Container Width:** `1240px` centered (`margin: 0 auto; padding: 0 20px;`)
- **Two-Column Profile Layout:**
  - Main Profile Column: `820px` (or `calc(100% - 340px)`)
  - Sticky Sidebar Column: `320px` (Analytics, Profile completion, Follow suggestions, Quick actions)
  - Gap: `24px`
- **Topbar Height:** `64px` fixed height, border-bottom `1px solid var(--color-border)`
- **Role Sidebar Width (Company Owner / Recruiter / Admin):** `240px` (expanded) / `64px` (collapsed)

### 3.2 Card Structure (Standard Profile Card)
```html
<div class="profile-card">
    <div class="card-header">
        <div class="header-left">
            <h2 class="card-title">Experience</h2>
            <span class="card-count-badge">3</span>
        </div>
        <div class="header-actions">
            <button class="btn-icon" id="btn-add-experience" title="Add experience">
                <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2"><path d="M12 5v14M5 12h14"/></svg>
            </button>
        </div>
    </div>
    <div class="card-body">
        <!-- Content List Items -->
    </div>
</div>
```

---

## 4. COMPONENT LIBRARY CONVENTIONS

### 4.1 Buttons
- **Primary Button (`.btn-primary`):**
  - Background: `var(--color-primary)` (`#2563EB`)
  - Color: `#FFFFFF`
  - Height: `38px` (Standard) / `44px` (Large)
  - Padding: `0 18px`
  - Border-radius: `var(--radius-sm)` (`6px` or `8px`)
  - Font: `13px / 600`
  - Hover: `background-color: var(--color-primary-hover)` (`#1D4ED8`)
- **Secondary / Outline Button (`.btn-outline`):**
  - Background: `transparent`
  - Border: `1px solid var(--color-border)` (`#E2E8F0`)
  - Color: `var(--color-text-primary)`
  - Hover: `background: var(--color-surface-hover)`
- **Destructive Button (`.btn-danger`):**
  - Background: `transparent` (or `#FEE2E2`)
  - Color: `#DC2626`
  - Hover: `background: #DC2626; color: #FFFFFF;`
- **Icon Action Button (`.btn-icon`):**
  - Dimensions: `32px x 32px` square
  - Border-radius: `50%` or `6px`
  - Hover: `background: var(--color-surface-hover); color: var(--color-primary);`

### 4.2 Form Inputs & Controls
- **Input Fields (`.input-field`, `.co-input-std`):**
  - Height: `38px`
  - Border: `1px solid #CBD5E1`
  - Border-radius: `8px`
  - Padding: `0 12px`
  - Font-size: `13px`
  - Focus state: `border-color: var(--color-primary); box-shadow: 0 0 0 2px var(--color-primary-light); outline: none;`
- **Textarea (`.input-textarea`, `.co-input-textarea`):**
  - Padding: `10px 12px`
  - Line-height: `1.5`
  - Border-radius: `8px`
  - Min-height: `100px`
- **Field Labels (`.field-label`, `.co-field-label`):**
  - Font-size: `12px`
  - Font-weight: `600`
  - Color: `var(--color-text-secondary)`
  - Margin-bottom: `6px`

### 4.3 Modal Dialogs
- **Overlay (`.modal-overlay`):** `position: fixed; inset: 0; background: rgba(15, 23, 42, 0.6); backdrop-filter: blur(4px); z-index: 1000; display: flex; align-items: center; justify-content: center;`
- **Modal Container (`.modal-container`):**
  - Width: `600px` (Standard) / `800px` (Wide multi-column)
  - Max-height: `90vh` with `overflow-y: auto`
  - Background: `var(--color-surface)`
  - Border-radius: `16px`
  - Box-shadow: `var(--shadow-lg)`
- **Header:** Sticky or top flex row with title, optional subtitle, and close `X` button.
- **Footer:** Fixed bottom flex row aligned right with Cancel and Save buttons.

### 4.4 Status Badges & Pills
- **Verified / Success:** Background `#ECFDF5`, Border `#A7F3D0`, Text `#047857`
- **Pending / In Review:** Background `#FFFBEB`, Border `#FDE68A`, Text `#B45309`
- **Rejected / Suspended:** Background `#FEF2F2`, Border `#FECACA`, Text `#B91C1C`
- **Role Badges:** Background `var(--color-primary-light)`, Border `var(--color-primary-border)`, Text `var(--color-primary)`

---

## 5. UI DEFECTS IN EXISTING PROFILE PAGES

The audit identified specific visual and behavioral defects across existing profile screens:

1. **Company Profile Editing (`app/company-owner/organization/company-profile`):**
   - **DOM-Only Saves:** Clicking save inside section edit modals updates only DOM text content (`company-profile.js:280-350`). Changes are not submitted to any API and disappear on refresh.
   - **Stub Header Save:** `#co-btn-save-profile` displays a fake toast with no API interaction.
   - **Hardcoded Media Links:** Photo gallery and executive contacts show static Unsplash and placeholder values.
2. **Recruiter Profile (`app/recruiter/profile`):**
   - Fallback text displays "Koram Yashwanth Reddy" when `/api/recruiter/profile` fails with 404.
   - Page lacks editing forms, photo upload, and bio management.
3. **Interviewer Profile (`app/interviewer/profile`):**
   - Displays hardcoded expertise and availability when `/api/interviewer/profile` fails with 404.
4. **Missing Profile Screens:**
   - Hiring Manager has no profile screen at all under `/app/hiring-manager/`.
   - Super Admin has no personal profile screen under `/app/superadmin/`.
5. **Missing Active Company Switcher:**
   - Company Owner topbar lacks a company dropdown/switcher, forcing multi-company owners into ambiguous first-company contexts.

---

## 6. COMPANY OWNER FILE CONVENTION COMPLIANCE

For any Company Owner feature folder, the strict 4-file structure is enforced:
1. `feature.html`
2. `feature.css`
3. `feature.js`
4. `feature.api.js`

Existing company owner profile folders adhere to this rule:
- `app/company-owner/profile/` (`profile.html`, `profile.css`, `profile.js`, `profile.api.js`)
- `app/company-owner/organization/company-profile/` (`company-profile.html`, `company-profile.css`, `company-profile.js`, `company-profile.api.js`)
- `app/company-owner/organization/departments/` (`departments.html`, `departments.css`, `departments.js`, `departments.api.js`)
- `app/company-owner/organization/roles-permissions/` (`roles-permissions.html`, `roles-permissions.css`, `roles-permissions.js`, `roles-permissions.api.js`)
- `app/company-owner/organization/team-invitations/` (`team-invitations.html`, `team-invitations.css`, `team-invitations.js`, `team-invitations.api.js`)

**Rule:** No `state.js`, `config.js`, `service.js`, `utils.js`, `controller.js`, `repository.js`, or `manager.js` may be introduced into Company Owner directories in subsequent modules.
