package com.hyrrapp.modules.support.knowledge.repository;

import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeCategoryEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportKnowledgeCategoryRepository extends JpaRepository<SupportKnowledgeCategoryEntity, Long> {

    Optional<SupportKnowledgeCategoryEntity> findByCategoryId(String categoryId);

    Optional<SupportKnowledgeCategoryEntity> findBySlug(String slug);

    boolean existsByCategoryId(String categoryId);

    boolean existsBySlug(String slug);

    List<SupportKnowledgeCategoryEntity> findByStatus(String status);

    List<SupportKnowledgeCategoryEntity> findByParentCategoryId(String parentCategoryId);

    List<SupportKnowledgeCategoryEntity> findAllByOrderByDisplayOrderAsc();
}
