package com.hyrrapp.modules.identity.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity @Table(name = "identity_login_states", indexes = @Index(name = "idx_identity_state_value", columnList = "state", unique = true))
@Getter @Setter @Builder @NoArgsConstructor @AllArgsConstructor
public class IdentityLoginState {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY) private Long id;
    @Column(nullable = false, unique = true, length = 120) private String state;
    @Column(nullable = false, length = 120) private String nonce;
    @Column(nullable = false, length = 200) private String codeVerifier;
    @ManyToOne(fetch = FetchType.LAZY, optional = false) @JoinColumn(name = "provider_id", nullable = false) private IdentityProviderConfiguration provider;
    @Column(name = "user_id") private Long userId;
    @Column(nullable = false) private LocalDateTime expiresAt;
    @Column(nullable = false) @Builder.Default private boolean used = false;
    @Column(nullable = false, length = 20) @Builder.Default private String purpose = "LOGIN";
    @Column(nullable = false, updatable = false) private LocalDateTime createdAt;
    @PrePersist void onCreate() { createdAt = LocalDateTime.now(); }
}
