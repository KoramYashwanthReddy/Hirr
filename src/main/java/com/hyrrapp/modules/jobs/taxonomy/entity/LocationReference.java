package com.hyrrapp.modules.jobs.taxonomy.entity;

import com.hyrrapp.modules.jobs.taxonomy.enums.LocationType;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "location_references",
        indexes = {
                @Index(name = "idx_location_references_norm", columnList = "normalized_name"),
                @Index(name = "idx_location_references_parent", columnList = "parent_id"),
                @Index(name = "idx_location_references_country", columnList = "country_code"),
                @Index(name = "idx_location_references_active_type", columnList = "is_active, type")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class LocationReference {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 30)
    private LocationType type;

    @Column(name = "code", length = 50)
    private String code;

    @Column(name = "name", nullable = false, length = 150)
    private String name;

    @Column(name = "normalized_name", nullable = false, length = 150)
    private String normalizedName;

    @Column(name = "country_code", length = 10)
    private String countryCode;

    @Column(name = "parent_id")
    private Long parentId;

    @Column(name = "is_active", nullable = false)
    @Builder.Default
    private Boolean isActive = true;

    @Column(name = "display_order", nullable = false)
    @Builder.Default
    private Integer displayOrder = 0;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        this.updatedAt = LocalDateTime.now();
        if (this.isActive == null) {
            this.isActive = true;
        }
        if (this.displayOrder == null) {
            this.displayOrder = 0;
        }
        if (this.normalizedName == null && this.name != null) {
            this.normalizedName = this.name.trim().toLowerCase().replaceAll("\\s+", " ");
        }
    }

    @PreUpdate
    protected void onUpdate() {
        this.updatedAt = LocalDateTime.now();
        if (this.isActive == null) {
            this.isActive = true;
        }
        if (this.name != null) {
            this.normalizedName = this.name.trim().toLowerCase().replaceAll("\\s+", " ");
        }
    }
}
