package com.hyrrapp.company.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(
        name = "companies",
        indexes = {
                @Index(name = "idx_companies_domain", columnList = "domain"),
                @Index(name = "idx_companies_status", columnList = "status"),
                @Index(name = "idx_companies_deleted_status", columnList = "deleted, status")
        }
)
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Company {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false)
    private String domain;

    private String website;
    private String logoUrl;
    private String industry;
    private String companySize;
    private String email;
    private String phone;
    private String address;
    private String country;
    private String state;
    private String city;

    @Column(name = "postal_code", length = 50)
    private String postalCode;

    @Column(length = 2000)
    private String description;

    @Builder.Default
    @Column(nullable = false, length = 30)
    private String status = "ACTIVE";

    @Builder.Default
    @Column(name = "verification_status", nullable = false, length = 30)
    private String verificationStatus = "UNVERIFIED";

    private String legalRegisteredName;
    private String businessRegistrationNo;
    private String taxIdEin;
    private Integer foundedYear;

    @Builder.Default
    @Column(name = "primary_brand_color", length = 20)
    private String primaryBrandColor = "#2563EB";

    @Builder.Default
    @Column(name = "secondary_brand_color", length = 20)
    private String secondaryBrandColor = "#0F172A";

    @Builder.Default
    @Column(nullable = false)
    private Boolean deleted = false;

    @Column(name = "deleted_at")
    private LocalDateTime deletedAt;

    @CreationTimestamp
    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}
