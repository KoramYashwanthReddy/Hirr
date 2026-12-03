# auth mapping source index

Mapping source lines 26, not unique endpoint count.

## Password recovery contract

- `POST /api/auth/forgot-password` always returns the same generic message. The response contains no account email, reset token, or reset URL.
- For an existing account, the service emails a one-time reset URL. The raw token is 256-bit random material; only its SHA-256 hash is stored, and the token expires after 15 minutes.
- `POST /api/auth/reset-password` accepts the token and a 12–72 character new password. Email is optional for older clients; the token identifies the account.
- A successful reset consumes the token, invalidates other outstanding reset links, revokes refresh tokens, and increments the credential version so older access JWTs are rejected.
- The production core profile requires `HYRRAPP_AUTH_PASSWORD_RESET_URL` to resolve to a non-local HTTPS URL. Configure the same public app URL for the optional identity service.

## Credential change and administrator reset contract

- `PUT /api/users/me/password` verifies the current password while holding a user-row write lock, rejects password reuse, and stores only the configured password hash.
- A successful self-service password change increments `credential_version`, revokes all refresh sessions and trusted devices, and records a security audit event. Earlier access JWTs fail credential-version validation; browser clients clear their local session and require sign-in again.
- `POST /api/admin/users/{id}/reset-password` and its `/api/app` alias never accept or return a password. It requests the same short-lived, single-use reset link as self-service recovery; the response does not disclose a reset token or link. Reset requests are audited, and Super Administrator targets remain protected by the existing role check.

## OTP and 2FA challenge contract

- `POST /api/auth/send-otp` and the 2FA challenge flow return delivery status, never the OTP. The code is sent only in the email body and is not written to logs or the email subject.
- OTP sends reserve a 60-second cooldown atomically. Redis keys use the OTP purpose plus a normalized SHA-256 email fingerprint; email verification, 2FA sign-in, and 2FA enrollment codes, attempt counters, and cooldowns are isolated from one another. Verification atomically enforces the five-attempt limit and consumes a matching code once. Development storage provides the same single-process behavior.
- Two-factor challenge tokens contain 256 bits of random material. Redis stores only a SHA-256-keyed challenge mapping with a 10-minute TTL; process-local challenge storage is for development when Redis is disabled.
- Email or challenge-store failures do not return a usable 2FA challenge. The API reports delivery/store failures with a service-unavailable response and cooldown responses with too-many-requests.

## Authenticated 2FA settings contract

- `GET /api/auth/2fa/status` reports the authenticated user's state; it never accepts an account identifier from the caller.
- `POST /api/auth/2fa/enable` requires the current password and sends an email OTP. It does not enable 2FA until `POST /api/auth/2fa/enable/verify` validates the six-digit code.
- `POST /api/auth/2fa/disable` requires the current password. Enrollment and disablement reject inactive or deleted accounts.
- A successful enrollment or disablement revokes refresh tokens and increments the user's credential version, invalidating existing access tokens. The frontend clears the local session and requires a fresh sign-in.
- Administrative user creation cannot mark 2FA as enabled. Each account holder must prove control of their mailbox through enrollment.

## Refresh credential browser contract

- Successful password, 2FA, OAuth, enterprise SSO, and refresh responses set `HYRR_REFRESH_TOKEN` as an `HttpOnly`, `SameSite=Strict` cookie scoped to `/api`. The raw refresh token is not serialized in JSON; authentication and challenge responses use `Cache-Control: no-store`.
- `POST /api/auth/refresh` and the identity-service refresh routes rotate the cookie. Browser clients send an empty JSON object and include same-origin credentials; older API clients may still submit a refresh token in the request body during migration.
- `POST /api/auth/logout` is idempotent, revokes the presented refresh credential when available, and expires the cookie. The refresh cookie uses `Secure` by default; the core `dev` profile disables that attribute for local HTTP. Set `REFRESH_COOKIE_SECURE=false` only for local HTTP identity-service development.
- The React and legacy browser clients share a Web Locks refresh mutex and retry one protected API request after a `401`. Raw refresh-token keys left by older releases are removed from browser storage.

## OAuth identity provisioning contract

- OAuth callbacks require a valid provider-bound, browser-bound state transaction and PKCE verifier. The returned provider identity must match the provider selected at initiation.
- Existing linked provider subjects may authenticate. Creating a new local account requires a nonblank, bounded provider email with an explicit verified-email assertion; email matching never links an OAuth identity to an existing local account.
- The Microsoft Graph `/me` client does not provide a verified-email assertion, so it can authenticate existing linked identities but cannot provision new accounts until a verifiable Microsoft email claim is implemented. This is intentional fail-closed behavior.

## IAM security audit contract

- IAM security events are written to the existing hash-chained platform audit store in a separate transaction, so failed authentication events survive rollback of the request transaction.
- Successful events are recorded after their business transaction commits. Audit persistence failures are reported to application logs and do not expose credentials or block the authentication flow.
- Persisted principals are masked, request metadata is bounded and control-character sanitized, and client IP uses the servlet remote address rather than untrusted forwarded headers.

- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L25 — @RequestMapping
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L40 — @PostMapping("/api/auth/send-otp")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L47 — @PostMapping("/api/auth/verify-otp")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L57 — @PostMapping("/api/auth/register")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L65 — @PostMapping("/api/auth/login")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L85 — @PostMapping("/api/auth/refresh")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L96 — @PostMapping("/api/auth/forgot-password")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L103 — @PostMapping("/api/auth/reset-password")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L110 — @GetMapping("/api/auth/me")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L118 — @GetMapping({"/api/auth/sessions", "/api/admin/profile/sessions"})
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L127 — @DeleteMapping({"/api/auth/sessions/{sessionId}", "/api/admin/profile/sessions/{sessionId}"})
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L136 — @DeleteMapping("/api/auth/sessions")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L145 — @PostMapping("/api/auth/logout")
- src/main/java/com/hyrrapp/modules/auth/controller/DeviceTrustController.java:L18 — @RequestMapping("/api/auth/device-trust")
- src/main/java/com/hyrrapp/modules/auth/controller/DeviceTrustController.java:L24 — @GetMapping("/info")
- src/main/java/com/hyrrapp/modules/auth/controller/DeviceTrustController.java:L33 — @PostMapping("/trust")
- src/main/java/com/hyrrapp/modules/auth/controller/OAuthController.java:L15 — @RequestMapping("/api/auth/oauth")
- src/main/java/com/hyrrapp/modules/auth/controller/OAuthController.java:L21 — @GetMapping({ "/{provider}", "/{provider}/url" })
- src/main/java/com/hyrrapp/modules/auth/controller/OAuthController.java:L28 — @GetMapping("/{provider}/callback")
- src/main/java/com/hyrrapp/modules/auth/controller/OAuthController.java:L38 — @PostMapping("/callback")
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java:L16 — @RequestMapping("/api/auth/2fa")
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java:L26 — @PostMapping("/verify")
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java:L37 — @PostMapping("/resend")
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java:L47 — @GetMapping("/status")
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java:L58 — @PostMapping("/enable")
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java:L69 — @PostMapping("/disable")

DTO candidates:

- src/main/java/com/hyrrapp/modules/auth/dto/AuthResponse.java
- src/main/java/com/hyrrapp/modules/auth/dto/DeviceInfoResponse.java
- src/main/java/com/hyrrapp/modules/auth/dto/ForgotPasswordRequest.java
- src/main/java/com/hyrrapp/modules/auth/dto/ForgotPasswordResponse.java
- src/main/java/com/hyrrapp/modules/auth/dto/LoginRequest.java
- src/main/java/com/hyrrapp/modules/auth/dto/OAuthCallbackRequest.java
- src/main/java/com/hyrrapp/modules/auth/dto/OAuthInitResponse.java
- src/main/java/com/hyrrapp/modules/auth/dto/OtpResponse.java
- src/main/java/com/hyrrapp/modules/auth/dto/RefreshTokenRequest.java
- src/main/java/com/hyrrapp/modules/auth/dto/RegisterRequest.java
- src/main/java/com/hyrrapp/modules/auth/dto/ResetPasswordRequest.java
- src/main/java/com/hyrrapp/modules/auth/dto/SendOtpRequest.java
- src/main/java/com/hyrrapp/modules/auth/dto/TrustDeviceRequest.java
- src/main/java/com/hyrrapp/modules/auth/dto/TrustDeviceResponse.java
- src/main/java/com/hyrrapp/modules/auth/dto/TwoFactorResendRequest.java
- src/main/java/com/hyrrapp/modules/auth/dto/TwoFactorStatusResponse.java
- src/main/java/com/hyrrapp/modules/auth/dto/TwoFactorToggleRequest.java
- src/main/java/com/hyrrapp/modules/auth/dto/TwoFactorVerifyRequest.java
- src/main/java/com/hyrrapp/modules/auth/dto/UserResponse.java
- src/main/java/com/hyrrapp/modules/auth/dto/UserSessionDto.java
- src/main/java/com/hyrrapp/modules/auth/dto/VerifyOtpRequest.java
