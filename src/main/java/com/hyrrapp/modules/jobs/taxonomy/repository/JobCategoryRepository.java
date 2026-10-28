package com.hyrrapp.modules.jobs.taxonomy.repository;

import com.hyrrapp.modules.jobs.taxonomy.entity.JobCategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface JobCategoryRepository extends JpaRepository<JobCategoryEntity, Long> {

    Optional<JobCategoryEntity> findBySlug(String slug);

    boolean existsBySlug(String slug);

    List<JobCategoryEntity> findByParentIdIsNullOrderByDisplayOrderAscNameAsc();

    List<JobCategoryEntity> findByParentIdOrderByDisplayOrderAscNameAsc(Long parentId);

    List<JobCategoryEntity> findByIsActiveTrueOrderByDisplayOrderAscNameAsc();

    List<JobCategoryEntity> findByParentIdIsNullAndIsActiveTrueOrderByDisplayOrderAscNameAsc();

    List<JobCategoryEntity> findByParentIdAndIsActiveTrueOrderByDisplayOrderAscNameAsc(Long parentId);

    @Query("SELECT c FROM JobCategoryEntity c WHERE LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.slug) LIKE LOWER(CONCAT('%', :query, '%')) ORDER BY c.displayOrder ASC, c.name ASC")
    List<JobCategoryEntity> searchCategories(@Param("query") String query);

    @Query("SELECT c FROM JobCategoryEntity c WHERE c.isActive = true AND (LOWER(c.name) LIKE LOWER(CONCAT('%', :query, '%')) OR LOWER(c.slug) LIKE LOWER(CONCAT('%', :query, '%'))) ORDER BY c.displayOrder ASC, c.name ASC")
    List<JobCategoryEntity> searchActiveCategories(@Param("query") String query);

    long countByParentId(Long parentId);
}
