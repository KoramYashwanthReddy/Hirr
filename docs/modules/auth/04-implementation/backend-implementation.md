# auth backend source inventory

- src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java
- src/main/java/com/hyrrapp/modules/auth/controller/DeviceTrustController.java
- src/main/java/com/hyrrapp/modules/auth/controller/OAuthController.java
- src/main/java/com/hyrrapp/modules/auth/controller/TwoFactorController.java

Services:

- src/main/java/com/hyrrapp/modules/auth/security/CustomUserDetailsService.java
- src/main/java/com/hyrrapp/modules/auth/service/AuthService.java
- src/main/java/com/hyrrapp/modules/auth/service/DeviceTrustService.java
- src/main/java/com/hyrrapp/modules/auth/service/OAuthService.java
- src/main/java/com/hyrrapp/modules/auth/service/OAuthStateService.java
- src/main/java/com/hyrrapp/modules/auth/service/OtpService.java
- src/main/java/com/hyrrapp/modules/auth/service/RefreshTokenService.java
- src/main/java/com/hyrrapp/modules/auth/service/TokenBlacklistService.java
- src/main/java/com/hyrrapp/modules/auth/service/TwoFactorService.java
- src/main/java/com/hyrrapp/modules/auth/service/UserSessionService.java

Repositories:

- src/main/java/com/hyrrapp/modules/auth/repository/ExternalIdentityRepository.java
- src/main/java/com/hyrrapp/modules/auth/repository/RefreshTokenRepository.java
- src/main/java/com/hyrrapp/modules/auth/repository/UserRepository.java

Entity=1, DTO=21. Behavior is not inferred from names.
