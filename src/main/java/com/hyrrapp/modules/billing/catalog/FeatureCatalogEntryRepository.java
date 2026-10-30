package com.hyrrapp.modules.billing.catalog;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeatureCatalogEntryRepository extends JpaRepository<FeatureCatalogEntryEntity, Long> {

    Optional<FeatureCatalogEntryEntity> findByFeatureKey(String featureKey);

    boolean existsByFeatureKey(String featureKey);

    List<FeatureCatalogEntryEntity> findAllByOrderByCategoryAscDisplayNameAsc();

    List<FeatureCatalogEntryEntity> findByCategory(FeatureCategory category);

    List<FeatureCatalogEntryEntity> findByAudience(FeatureAudience audience);

    List<FeatureCatalogEntryEntity> findByClassification(FeatureClassification classification);

    long countByClassification(FeatureClassification classification);

    long countByIsMandatoryTrue();

    List<FeatureCatalogEntryEntity> findByStatus(FeatureStatus status);

    @Query("SELECT f FROM FeatureCatalogEntryEntity f WHERE " +
            "(:category IS NULL OR f.category = :category) AND " +
            "(:audience IS NULL OR f.audience = :audience OR f.audience = com.hyrrapp.modules.billing.catalog.FeatureAudience.ALL) AND " +
            "(:classification IS NULL OR f.classification = :classification) AND " +
            "(:status IS NULL OR f.status = :status) " +
            "ORDER BY f.category ASC, f.displayName ASC")
    List<FeatureCatalogEntryEntity> findWithFilters(
            @Param("category") FeatureCategory category,
            @Param("audience") FeatureAudience audience,
            @Param("classification") FeatureClassification classification,
            @Param("status") FeatureStatus status
    );

    @Query("SELECT f FROM FeatureCatalogEntryEntity f WHERE " +
            "(:category IS NULL OR f.category = :category) AND " +
            "(:audience IS NULL OR f.audience = :audience OR f.audience = com.hyrrapp.modules.billing.catalog.FeatureAudience.ALL) AND " +
            "(:classification IS NULL OR f.classification = :classification) AND " +
            "(:status IS NULL OR f.status = :status) AND " +
            "(LOWER(f.featureKey) LIKE :pattern OR " +
            " LOWER(f.displayName) LIKE :pattern OR " +
            " LOWER(f.description) LIKE :pattern) " +
            "ORDER BY f.category ASC, f.displayName ASC")
    List<FeatureCatalogEntryEntity> searchFeaturesWithPattern(
            @Param("category") FeatureCategory category,
            @Param("audience") FeatureAudience audience,
            @Param("classification") FeatureClassification classification,
            @Param("status") FeatureStatus status,
            @Param("pattern") String pattern
    );

    default List<FeatureCatalogEntryEntity> searchFeatures(
            FeatureCategory category,
            FeatureAudience audience,
            FeatureClassification classification,
            FeatureStatus status,
            String searchTerm
    ) {
        if (searchTerm == null || searchTerm.trim().isEmpty()) {
            return findWithFilters(category, audience, classification, status);
        }
        String pattern = "%" + searchTerm.trim().toLowerCase() + "%";
        return searchFeaturesWithPattern(category, audience, classification, status, pattern);
    }
}

