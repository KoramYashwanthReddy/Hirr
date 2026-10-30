package com.hyrrapp.modules.recruitment.repository;

import com.hyrrapp.modules.recruitment.entity.RecruitmentCommunicationTemplate;
import com.hyrrapp.modules.recruitment.enums.CommunicationCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecruitmentCommunicationTemplateRepository extends JpaRepository<RecruitmentCommunicationTemplate, Long> {

    @Query("SELECT t FROM RecruitmentCommunicationTemplate t " +
           "WHERE (t.companyId = :companyId OR t.companyId IS NULL) AND t.isActive = true " +
           "ORDER BY t.category ASC, t.templateName ASC")
    List<RecruitmentCommunicationTemplate> findActiveTemplatesForCompany(@Param("companyId") Long companyId);

    Optional<RecruitmentCommunicationTemplate> findByTemplateKeyAndCompanyId(String templateKey, Long companyId);

    Optional<RecruitmentCommunicationTemplate> findByTemplateKeyAndIsSystemDefaultTrue(String templateKey);

    Optional<RecruitmentCommunicationTemplate> findFirstByTemplateKeyAndIsActiveTrue(String templateKey);

    List<RecruitmentCommunicationTemplate> findByCategoryAndIsActiveTrue(CommunicationCategory category);
}

