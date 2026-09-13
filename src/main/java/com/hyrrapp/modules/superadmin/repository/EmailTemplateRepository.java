package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.EmailTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface EmailTemplateRepository extends JpaRepository<EmailTemplate, Long> {

    Optional<EmailTemplate> findByTemplateKey(String templateKey);

    boolean existsByTemplateKey(String templateKey);

    @Query("SELECT e FROM EmailTemplate e WHERE " +
           "(:category IS NULL OR :category = '' OR :category = 'all' OR LOWER(e.category) = LOWER(:category)) AND " +
           "(:search IS NULL OR :search = '' OR LOWER(e.name) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(e.description) LIKE LOWER(CONCAT('%', :search, '%')) OR LOWER(e.subject) LIKE LOWER(CONCAT('%', :search, '%'))) " +
           "ORDER BY e.updatedAt DESC")
    List<EmailTemplate> filterTemplates(@Param("search") String search, @Param("category") String category);
}
