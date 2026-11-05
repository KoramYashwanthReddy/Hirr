# Module 05: Frontend Integration & Reverse-Proxy Architecture

## 1. Executive Summary

A critical requirement of Module 05 is to ensure that the introduction of `hyrrapp-gateway` (running on port `8080`) maintains complete, transparent backward compatibility with the frontend user interface. The frontend application for HirrApp consists of modern, modular HTML, CSS, and Vanilla JavaScript assets served via an NGINX container.

Because the frontend was historically designed to access backend APIs via relative paths (e.g., `/api/...`) rather than hardcoded hostnames or ports, integrating the API Gateway required zero breaking changes to frontend source code. The edge NGINX reverse-proxy routes all `/api/` REST requests and `/ws/` WebSocket connections directly to `hyrrapp-gateway:8080`, which then performs perimeter security validation, rate limiting, and intelligent downstream routing.

---

## 2. Frontend Technology Stack & Topology

| Layer | Technology | Details |
| :--- | :--- | :--- |
| **Web Server / Edge Proxy** | NGINX Alpine | Serves static assets, terminates edge HTTP, reverse-proxies `/api/` and `/ws/` |
| **Client Core** | Vanilla JavaScript (ES6 Modules) | Zero heavy JS frameworks; high-performance standard DOM APIs |
| **Styling** | Modern CSS / Custom Variables | Responsive layouts, CSS Grid, Flexbox, dark/light themes |
| **API Client** | Native `fetch` with Interceptors | Centralized HTTP client wrapper (`apiClient.js` / `app.js`) |
| **State & Storage** | `localStorage` & Session State | JWT access token storage (`bearerToken`), tenant context |
| **Gateway Endpoint** | `http://${GATEWAY_HOST:-hyrrapp-gateway}:${GATEWAY_PORT:-8080}` | Resolved dynamically via Docker DNS / environment variables |

---

## 3. Edge Reverse-Proxy Configuration (`frontend/nginx.conf`)

The edge NGINX server serves as the initial entry point for user browsers, hosting the static assets while delegating backend traffic to `hyrrapp-gateway`:

```nginx
server {
    listen 80;
    server_name localhost;

    root /usr/share/nginx/html;
    index index.html;

    # Gzip compression for static assets
    gzip on;
    gzip_types text/plain text/css application/json application/javascript text/xml application/xml application/xml+rss text/javascript;

    # Static asset delivery with SPA fallback
    location / {
        try_files $uri $uri/ /index.html;
    }

    # API Gateway Reverse Proxy
    location /api/ {
        proxy_pass http://${GATEWAY_HOST:-hyrrapp-gateway}:${GATEWAY_PORT:-8080}/api/;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection 'upgrade';
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_set_header X-Forwarded-Proto $scheme;
        proxy_cache_bypass $http_upgrade;

        # Timeouts aligned with Gateway limits
        proxy_connect_timeout 60s;
        proxy_send_timeout 60s;
        proxy_read_timeout 60s;
    }

    # WebSocket Proxy for Notifications & Real-Time Messaging
    location /ws/ {
        proxy_pass http://${GATEWAY_HOST:-hyrrapp-gateway}:${GATEWAY_PORT:-8080}/ws/;
        proxy_http_version 1.1;
        proxy_set_header Upgrade $http_upgrade;
        proxy_set_header Connection "Upgrade";
        proxy_set_header Host $host;
        proxy_set_header X-Real-IP $remote_addr;
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for;
        proxy_read_timeout 86400s;
        proxy_send_timeout 86400s;
    }
}
```

### Key Architectural Characteristics
1. **Dynamic Host Resolution**: `GATEWAY_HOST` defaults to `hyrrapp-gateway` in containerized production networks, with a configurable fallback.
2. **WebSocket Support**: Connection upgrade headers (`Upgrade`, `Connection: "Upgrade"`) allow persistent real-time streaming connections through the gateway.
3. **Preservation of Client IP**: `X-Real-IP` and `X-Forwarded-For` are forwarded to the Gateway, which feeds the edge rate-limiting and audit-logging engines.

---

## 4. Client-Side API Communication Patterns

### 4.1 Relative Path Convention
Across all frontend modules (authentication, job listings, candidate profiles, applications, messaging, notifications, analytics), all HTTP calls utilize relative URIs:

```javascript
// Excerpt from frontend client code
async function request(endpoint, options = {}) {
    const token = localStorage.getItem('token');
    const headers = {
        'Content-Type': 'application/json',
        ...(token ? { 'Authorization': `Bearer ${token}` } : {}),
        ...options.headers
    };

    const response = await fetch(`/api${endpoint}`, {
        ...options,
        headers
    });

    if (response.status === 401) {
        handleUnauthorized();
        throw new Error('Unauthorized');
    }

    return response;
}
```

Because requests originate from `/api/...`, the browser directs them to the host serving the page. NGINX intercepts `/api/*` and delegates to `hyrrapp-gateway`, rendering the internal microservices topology completely invisible and decoupled from the client.

### 4.2 Authentication Flow
1. **Login Request**: User enters credentials on `login.html`. Form submits `POST /api/auth/login`.
2. **Gateway Perimeter Check**: `hyrrapp-gateway` classifies `/api/auth/login` under the `auth` rate-limiting tier (strict 10 req/min per IP) to prevent credential stuffing.
3. **Forwarding to Downstream**: Gateway routes request to `identity-service:8081` (or legacy monolith during cutover).
4. **Token Storage**: On HTTP 200, frontend extracts the signed JWT and stores it in `localStorage.setItem('token', data.token)`.
5. **Subsequent Authorized Calls**: Frontend attaches `Authorization: Bearer <jwt>` on all requests. Gateway inspects, verifies HMAC signature, strips any spoofed downstream identity headers, injects authoritative `x-user-id`, `x-user-email`, and `x-user-roles`, and routes to the target service.

### 4.3 Multipart File Upload Handling (Resumes & Documents)
Candidate resume uploads and company branding assets are submitted as `multipart/form-data`:
- **Route**: `POST /api/profiles/resume` or `POST /api/companies/logo`
- **Gateway Limit**: Gateway enforces a `10 MB` payload boundary for `/api/profiles/resume` (configured via `hyrrapp.gateway.limits.max-upload-size-bytes=10485760`).
- **Stream Forwarding**: The Gateway buffers or streams the multipart payload without modifying boundaries or encoding, delivering binary integrity to the profile storage service.

---

## 5. Backward Compatibility & Zero Frontend Code Modification

| Aspect | Monolith Direct State | Module 05 Gateway State | Impact on Frontend |
| :--- | :--- | :--- | :--- |
| **API Base URL** | `/api/*` (proxied to 8081) | `/api/*` (proxied to 8080) | **Zero Changes**: NGINX `proxy_pass` updated |
| **Authentication Header** | `Authorization: Bearer <jwt>` | `Authorization: Bearer <jwt>` | **Zero Changes**: Standard RFC 6750 header preserved |
| **Route Endpoints** | All 68 routes on monolith | All 68 routes on Gateway registry | **Zero Changes**: URL structure 100% identical |
| **Error Format** | JSON `{ "timestamp", "status", "error", "message" }` | JSON `{ "error", "status", "message", "timestamp" }` | **Zero Changes**: Error parsing compatible |
| **CORS Configuration** | Backend monolith CORS filters | Gateway centralized CORS policy | **Zero Changes**: Allowed origins centrally managed |
| **WebSocket Endpoints** | `/ws/*` on port 8081 | `/ws/*` on port 8080 | **Zero Changes**: Same relative path `/ws` |

---

## 6. Verification and Acceptance

1. **Path Transparency**: Every one of the 68 verified backend routes matches the exact relative URLs called by the frontend codebase.
2. **Security Transparency**: Client-side authentication tokens continue to function without renewal or schema modification.
3. **No Breaking Changes**: Frontend codebase requires zero modifications to work with `hyrrapp-gateway`.

