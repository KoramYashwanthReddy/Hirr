package com.hyrrapp.identity.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Entity
@Table(name = "auth_otp_challenges", indexes = {
        @Index(name = "idx_identity_otp_email_purpose_created", columnList = "email, purpose, created_at")
})
@Getter
@Setter
@NoArgsConstructor
public class IdentityOtpChallenge {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", foreignKey = @ForeignKey(name = "fk_identity_otp_user"))
    private IdentityUser user;

    @Column(name = "email", nullable = false, length = 100)
    private String email;

    @Column(name = "purpose", nullable = false, length = 32)
    private String purpose;

    @Column(name = "challenge_token_hash", length = 64)
    private String challengeTokenHash;

    @Column(name = "code_hash", nullable = false, length = 64)
    private String codeHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "last_sent_at", nullable = false)
    private Instant lastSentAt;

    @Column(name = "failed_attempts", nullable = false)
    private int failedAttempts;

    @Column(name = "resend_count", nullable = false)
    private int resendCount;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();
}
