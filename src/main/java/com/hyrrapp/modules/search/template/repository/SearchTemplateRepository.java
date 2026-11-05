package com.hyrrapp.modules.search.template.repository;

import com.hyrrapp.modules.search.template.entity.SearchTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SearchTemplateRepository extends JpaRepository<SearchTemplate, Long> {

    Optional<SearchTemplate> findByTemplateId(String templateId);

    Optional<SearchTemplate> findByTemplateIdAndUserId(String templateId, Long userId);

    Page<SearchTemplate> findByUserId(Long userId, Pageable pageable);

    List<SearchTemplate> findByUserId(Long userId);

    long countByUserId(Long userId);

    @Query("SELECT t FROM SearchTemplate t WHERE t.userId = :userId " +
           "AND (:category IS NULL OR t.category = :category) " +
           "AND (:domain IS NULL OR t.domain = :domain) " +
           "AND (:searchQuery IS NULL OR LOWER(t.name) LIKE LOWER(CONCAT('%', :searchQuery, '%')) OR LOWER(t.description) LIKE LOWER(CONCAT('%', :searchQuery, '%')) OR LOWER(t.tagsJson) LIKE LOWER(CONCAT('%', :searchQuery, '%')))")
    Page<SearchTemplate> searchTemplates(
            @Param("userId") Long userId,
            @Param("category") String category,
            @Param("domain") String domain,
            @Param("searchQuery") String searchQuery,
            Pageable pageable
    );

    boolean existsByUserIdAndName(Long userId, String name);

    @Modifying
    @Query("DELETE FROM SearchTemplate t WHERE t.templateId = :templateId AND t.userId = :userId")
    void deleteByTemplateIdAndUserId(@Param("templateId") String templateId, @Param("userId") Long userId);
}

