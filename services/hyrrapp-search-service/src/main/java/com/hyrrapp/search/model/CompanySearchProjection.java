package com.hyrrapp.search.model;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "search_company_projections")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanySearchProjection {

    @Id
    private Long id;

    @Column(nullable = false)
    private String name;

    private String industry;

    private String location;

    @Column(columnDefinition = "TEXT")
    private String description;

    private String website;

    @Column(name = "size_range")
    private String sizeRange;

    @Column(name = "logo_url")
    private String logoUrl;

    @Builder.Default
    @Column(name = "active_jobs_count")
    private Integer activeJobsCount = 0;

    @Builder.Default
    private Boolean verified = true;

    @Builder.Default
    private String status = "ACTIVE";

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
