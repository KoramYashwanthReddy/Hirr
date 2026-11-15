package com.hyrrapp.common.sso.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_sso_auth_transactions",
        indexes = {
                @Index(name = "idx_sso_tx_state", columnList = "state"),
                @Index(name = "idx_sso_tx_expires_at", columnList = "expires_at")
        })
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SsoAuthTransactionEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transaction_id", nullable = false, unique = true, length = 64)
    private String transactionId;

    @Column(name = "config_id", nullable = false, length = 64)
    private String configId;

    @Column(name = "company_id", nullable = false)
    private Long companyId;

    @Column(name = "state", nullable = false, unique = true, length = 128)
    private String state;

    @Column(name = "nonce", nullable = false, length = 128)
    private String nonce;

    @Column(name = "code_verifier", nullable = false, length = 128)
    private String codeVerifier;

    @Column(name = "redirect_uri", nullable = false, length = 500)
    private String redirectUri;

    @Column(name = "status", nullable = false, length = 32)
    @Builder.Default
    private String status = "PENDING"; // PENDING, COMPLETED, EXPIRED, FAILED

    @Column(name = "initiated_ip", length = 64)
    private String initiatedIp;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "created_at", nullable = false)
    @Builder.Default
    private Instant createdAt = Instant.now();
}

