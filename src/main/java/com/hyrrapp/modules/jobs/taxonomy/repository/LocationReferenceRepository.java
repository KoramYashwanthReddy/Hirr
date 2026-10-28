package com.hyrrapp.modules.jobs.taxonomy.repository;

import com.hyrrapp.modules.jobs.taxonomy.entity.LocationReference;
import com.hyrrapp.modules.jobs.taxonomy.enums.LocationType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface LocationReferenceRepository extends JpaRepository<LocationReference, Long> {

    List<LocationReference> findByTypeAndIsActiveTrueOrderByDisplayOrderAscNameAsc(LocationType type);

    List<LocationReference> findByParentIdAndIsActiveTrueOrderByDisplayOrderAscNameAsc(Long parentId);

    List<LocationReference> findByCountryCodeAndIsActiveTrueOrderByDisplayOrderAscNameAsc(String countryCode);

    Optional<LocationReference> findByNormalizedNameAndType(String normalizedName, LocationType type);

    Optional<LocationReference> findByCodeAndType(String code, LocationType type);

    @Query("SELECT l FROM LocationReference l WHERE l.isActive = true AND (LOWER(l.name) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(l.code) LIKE LOWER(CONCAT('%', :query, '%'))) ORDER BY l.displayOrder ASC, l.name ASC")
    List<LocationReference> searchActiveLocations(@Param("query") String query);

    @Query("SELECT l FROM LocationReference l WHERE LOWER(l.name) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(l.code) LIKE LOWER(CONCAT('%', :query, '%')) ORDER BY l.displayOrder ASC, l.name ASC")
    List<LocationReference> searchAllLocations(@Param("query") String query);
}
