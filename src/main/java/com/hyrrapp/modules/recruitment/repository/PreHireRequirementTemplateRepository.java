package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.PreHireRequirementTemplate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface PreHireRequirementTemplateRepository extends JpaRepository<PreHireRequirementTemplate, Long> {

    @Query("SELECT t FROM PreHireRequirementTemplate t " +
           "WHERE (t.companyId = :companyId OR t.companyId IS NULL) AND t.isActive = true " +
           "ORDER BY t.displayOrder ASC")
    List<PreHireRequirementTemplate> findActiveTemplatesForCompany(@Param("companyId") Long companyId);

    List<PreHireRequirementTemplate> findByCompanyIdAndIsActiveTrue(Long companyId);

    List<PreHireRequirementTemplate> findByIsActiveTrueAndCompanyIdIsNull();

    Optional<PreHireRequirementTemplate> findByRequirementKeyAndCompanyId(String requirementKey, Long companyId);

    boolean existsByRequirementKeyAndCompanyId(String requirementKey, Long companyId);
}

