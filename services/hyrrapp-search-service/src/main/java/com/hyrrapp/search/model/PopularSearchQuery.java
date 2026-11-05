package com.hyrrapp.search.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "search_popular_queries")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PopularSearchQuery {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String query;

    @Column(name = "normalized_query", nullable = false)
    private String normalizedQuery;

    @Builder.Default
    @Column(nullable = false)
    private String category = "ALL";

    @Column(name = "tenant_id")
    private Long tenantId;

    @Builder.Default
    @Column(name = "search_count", nullable = false)
    private Long searchCount = 1L;

    @Builder.Default
    @Column(name = "unique_users_count", nullable = false)
    private Long uniqueUsersCount = 1L;

    @Column(name = "last_searched_at", nullable = false)
    private LocalDateTime lastSearchedAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}

