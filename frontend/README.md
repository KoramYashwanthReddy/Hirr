# HirrApp Frontend Application

Enterprise static frontend for **HirrApp — Smart Job Application & Collaborative Recruitment Management System**.

Separated from the Spring Boot backend into an independently deployable microservice container with zero external runtime frameworks (Vanilla ES6+ JavaScript, Semantic HTML5, Modular CSS3).

---

## Directory Structure

```
frontend/
├── app/                  # Role-based feature workspaces
│   ├── admin/            # Administrator management console
│   ├── company-admin/    # Company Administrator workspace
│   ├── company-owner/    # Company Owner executive suite
│   ├── hiring-manager/   # Requisitions & candidate approval pipeline
│   ├── individual-poster/# Individual Job Poster workspace
│   ├── integrations/     # Integration portal & webhook management
│   ├── interviewer/      # Interviewer schedule & evaluation cards
│   ├── onboarding/       # Multi-tenant organization onboarding
│   ├── recruiter/        # Talent sourcing & ATS pipeline management
│   ├── superadmin/       # System-wide platform governance & billing
│   └── user/             # Candidate job seeker workspace
├── assets/               # Brand assets, SVGs, favicon, and images
├── auth/                 # Authentication views (Login, Register, 2FA, OAuth)
├── css/                  # Shared styling sheets, resets, and variables
├── js/                   # Core client logic, API adapters, and utilities
│   ├── api/              # Centralized API client & service adapters
│   ├── components/       # Reusable UI component modules
│   └── core/             # Session storage, token security, and events
├── landing/              # Public marketing, pricing, and documentation pages
├── tests/                # Automated Node.js contract & unit test suites
├── 401.html              # Unauthorized status page
├── 404.html              # Not found status page
├── 500.html              # Server error status page
├── index.html            # Public root entry redirect
├── oauth-callback.html   # OAuth provider redirect receiver
├── Dockerfile            # Production Nginx Alpine container definition
├── nginx.conf            # Reverse-proxy & static file server configuration
└── package.json          # Node.js test & development configuration
```

---

## Architectural Principles & Conventions

1. **Zero Runtime Frameworks**: 100% standard web technologies (HTML5, CSS3, Vanilla JavaScript Modules).
2. **Feature File Symmetry**: Each feature subfolder follows standard modular conventions:
   - `feature.html`: View structure and semantic elements.
   - `feature.css`: Scoped view styles.
   - `feature.js`: DOM manipulation, reactive bindings, and state.
   - `feature.api.js`: Type-safe HTTP calls using centralized API client.
3. **Gateway-Centric Communication**:
   - In production, browser requests call `/api/*` and `/ws/*` relative to host origin.
   - Nginx (or Kubernetes Ingress) routes `/api/` traffic directly to `hyrrapp-gateway:8080`.
   - Prevents hardcoded URLs and token leaks to external domains.
4. **Environment Configuration**:
   - `js/api/api-config.js` dynamically resolves the base URL in order:
     1. Explicit runtime call: `apiConfig.setBaseUrl(url)`
     2. Global window object: `window.HIRR_CONFIG.API_BASE_URL`
     3. Meta tag in document head: `<meta name="hyrr-api-base-url" content="...">`
     4. Default: Empty string `''` (same-origin relative paths).

---

## Running Locally

### Option 1: Using npm (Node.js)
```bash
cd frontend
npm start
# Server starts at http://localhost:3000
```

### Option 2: Using Python 3
```bash
cd frontend
python -m http.server 3000
```

### Option 3: Using Docker
```bash
docker build -t hyrrapp-frontend:latest ./frontend
docker run -p 3000:80 hyrrapp-frontend:latest
```

---

## Executing Automated Frontend Tests

The frontend includes 85 automated test suites covering contract integrity, role boundaries, API normalization, XSS prevention, and state transitions using Node.js's native test runner (`node:test`).

From repository root:
```bash
node --test frontend/tests/*.test.mjs
```

From the `frontend/` directory:
```bash
npm test
```
