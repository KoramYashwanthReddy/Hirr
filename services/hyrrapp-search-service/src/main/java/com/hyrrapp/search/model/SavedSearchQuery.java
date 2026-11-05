package com.hyrrapp.search.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "search_saved_queries")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SavedSearchQuery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "query_id", nullable = false, unique = true, length = 64)
    private String queryId;

    @Column(name = "name", nullable = false, length = 255)
    private String name;

    @Column(name = "description", length = 1000)
    private String description;

    @Column(name = "domain", nullable = false, length = 50)
    private String domain;

    @Column(name = "owner_user_id", nullable = false)
    private Long ownerUserId;

    @Column(name = "tenant_id", nullable = false)
    private Long tenantId;

    @Column(name = "query_definition_json", nullable = false, columnDefinition = "TEXT")
    private String queryDefinitionJson;

    @Column(name = "compiled_boolean_query", columnDefinition = "TEXT")
    private String compiledBooleanQuery;

    @Builder.Default
    @Column(name = "schema_version", nullable = false)
    private Integer schemaVersion = 1;

    @Builder.Default
    @Column(name = "visibility", nullable = false, length = 50)
    private String visibility = "PRIVATE";

    @Column(name = "labels", length = 500)
    private String labels;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @Column(name = "last_executed_at")
    private LocalDateTime lastExecutedAt;

    @Builder.Default
    @Column(name = "execution_count", nullable = false)
    private Integer executionCount = 0;
}

