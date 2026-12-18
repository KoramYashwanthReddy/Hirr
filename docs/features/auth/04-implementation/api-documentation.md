# auth mapping source index

Mapping source lines 26, not unique endpoint count.

- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L25 — @RequestMapping
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L40 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L47 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L57 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L65 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L85 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L96 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L103 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L110 — @GetMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L118 — @GetMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L127 — @DeleteMapping({"[api-route-redacted]", "[api-route-redacted]"})
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L136 — @DeleteMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java:L145 — @PostMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/DeviceTrustController.java:L18 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/DeviceTrustController.java:L24 — @GetMapping("/info")
- src/main/java/com/hyrrapp/modules/auth/controller/DeviceTrustController.java:L33 — @PostMapping("/trust")
- src/main/java/com/hyrrapp/modules/auth/controller/OAuthController.java:L15 — @RequestMapping("[api-route-redacted]")
- src/main/java/com/hyrrapp/modules/auth/controller/OAuthController.java:L21 — @GetMapping({ "/{provider}", "/{provider}/url" })
- src/main/java/com/hyrrapp/modules/auth/controller/OAuthController.java:L28 — @GetMapping("/{provider}/callback")
- src/main/java/com/hyrrapp/modules/auth/controller/OAuthController.java:L38 — @PostMapping("/callback")
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java:L16 — @RequestMapping("[api-route-redacted]")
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
