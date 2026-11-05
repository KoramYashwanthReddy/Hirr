package com.hyrrapp.search.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Entity representing active search session context (Module 64).
 */
@Entity
@Table(name = "search_session_contexts")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SearchSessionContext {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "session_id", nullable = false, length = 128)
    private String sessionId;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "domain", nullable = false, length = 50)
    private String domain;

    @Column(name = "raw_query", columnDefinition = "TEXT")
    private String rawQuery;

    @Column(name = "compiled_boolean_query", columnDefinition = "TEXT")
    private String compiledBooleanQuery;

    @Column(name = "structured_context_json", nullable = false, columnDefinition = "TEXT")
    private String structuredContextJson;

    @Column(name = "context_version", nullable = false)
    private Integer contextVersion;

    @Column(name = "last_operation", nullable = false, length = 50)
    private String lastOperation;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;
}

