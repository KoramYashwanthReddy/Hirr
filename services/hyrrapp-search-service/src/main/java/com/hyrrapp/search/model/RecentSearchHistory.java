package com.hyrrapp.search.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "search_recent_history")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecentSearchHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false)
    private String query;

    @Builder.Default
    private String category = "ALL";

    @Column(name = "tenant_id")
    private Long tenantId;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;
}
