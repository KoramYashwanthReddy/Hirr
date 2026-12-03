package com.hyrrapp.identity.controller;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.common.contract.identity.UserPrincipalDto;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.identity.dto.UserResponse;
import com.hyrrapp.identity.security.IdentityJwtTokenProvider;
import com.hyrrapp.identity.service.IdentityAuthService;
import com.hyrrapp.identity.service.IdentityRefreshTokenService;
import io.jsonwebtoken.Claims;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@Slf4j
@RestController
@RequestMapping("/internal/v1/identity")
@RequiredArgsConstructor
@PreAuthorize("hasRole('INTERNAL_SERVICE')")
public class InternalIdentityController {

    private final IdentityAuthService authService;
    private final IdentityJwtTokenProvider tokenProvider;
    private final IdentityRefreshTokenService refreshTokenService;

    @GetMapping("/users/{id}")
    public ResponseEntity<ApiResponse<UserPrincipalDto>> getUserById(@PathVariable Long id) {
        UserResponse user = authService.getUserById(id);
        UserPrincipalDto principal = toPrincipalDto(user);
        return ResponseEntity.ok(ApiResponse.success("User principal retrieved", principal));
    }

    @GetMapping("/users/by-email")
    public ResponseEntity<ApiResponse<UserPrincipalDto>> getUserByEmail(@RequestParam String email) {
        UserResponse user = authService.getCurrentUser(email);
        UserPrincipalDto principal = toPrincipalDto(user);
        return ResponseEntity.ok(ApiResponse.success("User principal retrieved", principal));
    }

    @PostMapping("/verify-token")
    public ResponseEntity<ApiResponse<UserPrincipalDto>> verifyToken(@RequestBody Map<String, String> payload) {
        String token = payload != null ? payload.get("token") : null;
        if (token == null || !tokenProvider.validateToken(token)) {
            throw new UnauthorizedException("Invalid, expired, or malformed token");
        }

        Claims claims = tokenProvider.getClaimsFromToken(token);
        if (!refreshTokenService.isAccessTokenSessionActive(claims)) {
            throw new UnauthorizedException("Invalid, expired, or revoked token");
        }
        String email = claims.getSubject();
        Long userId = claims.get("userId", Long.class);
        String role = claims.get("role", String.class);

        UserPrincipalDto principal = UserPrincipalDto.builder()
                .userId(userId)
                .email(email)
                .roles(role != null ? List.of(role) : List.of("USER"))
                .permissions(List.of())
                .build();

        return ResponseEntity.ok(ApiResponse.success("Token verified successfully", principal));
    }

    private UserPrincipalDto toPrincipalDto(UserResponse user) {
        return UserPrincipalDto.builder()
                .userId(user.getId())
                .email(user.getEmail())
                .roles(user.getRole() != null ? List.of(user.getRole().name()) : List.of("USER"))
                .permissions(List.of())
                .build();
    }
}
