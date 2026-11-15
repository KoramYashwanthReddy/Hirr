package com.hyrrapp.modules.support.omnichannel.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Entity
@Table(name = "app_omnichannel_verified_identities")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelVerifiedIdentityEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "identity_id", nullable = false, unique = true, length = 64)
    private String identityId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "user_email", nullable = false, length = 256)
    private String userEmail;

    @Column(name = "company_id", nullable = false, length = 128)
    @Builder.Default
    private String companyId = "GLOBAL";

    @Column(name = "channel_id", nullable = false, length = 64)
    private String channelId;

    @Column(name = "external_endpoint", nullable = false, length = 256)
    private String externalEndpoint;

    @Column(name = "verification_status", nullable = false, length = 32)
    @Builder.Default
    private String verificationStatus = "VERIFIED";

    @Column(name = "verification_method", nullable = false, length = 64)
    private String verificationMethod;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @PrePersist
    protected void onCreate() {
        Instant now = Instant.now();
        if (this.createdAt == null) this.createdAt = now;
        if (this.updatedAt == null) this.updatedAt = now;
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = Instant.now();
    }
}

