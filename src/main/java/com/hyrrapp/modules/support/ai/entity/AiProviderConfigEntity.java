package com.hyrrapp.modules.support.ai.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Entity
@Table(
        name = "support_ai_provider_configs",
        indexes = {
                @Index(name = "idx_saipc_is_enabled", columnList = "is_enabled"),
                @Index(name = "idx_saipc_is_primary", columnList = "is_primary")
        }
)
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiProviderConfigEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "provider_id", nullable = false, unique = true, length = 64)
    private String providerId;

    @Column(name = "provider_name", nullable = false, length = 128)
    private String providerName;

    @Column(name = "model_identifier", nullable = false, length = 128)
    private String modelIdentifier;

    @Column(name = "endpoint_url", length = 512)
    private String endpointUrl;

    @Column(name = "is_enabled", nullable = false)
    @Builder.Default
    private Boolean isEnabled = true;

    @Column(name = "is_primary", nullable = false)
    @Builder.Default
    private Boolean isPrimary = false;

    @Column(name = "timeout_ms", nullable = false)
    @Builder.Default
    private Integer timeoutMs = 10000;

    @Column(name = "max_input_tokens", nullable = false)
    @Builder.Default
    private Integer maxInputTokens = 4096;

    @Column(name = "max_output_tokens", nullable = false)
    @Builder.Default
    private Integer maxOutputTokens = 1024;

    @Column(name = "temperature", precision = 3, scale = 2, nullable = false)
    @Builder.Default
    private BigDecimal temperature = new BigDecimal("0.20");

    @Column(name = "max_concurrent_requests", nullable = false)
    @Builder.Default
    private Integer maxConcurrentRequests = 20;

    @Column(name = "supports_streaming", nullable = false)
    @Builder.Default
    private Boolean supportsStreaming = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;
}

