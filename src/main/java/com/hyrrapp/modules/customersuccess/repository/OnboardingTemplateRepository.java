package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.OnboardingTemplateEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OnboardingTemplateRepository extends JpaRepository<OnboardingTemplateEntity, Long> {

    Optional<OnboardingTemplateEntity> findByTemplateId(String templateId);

    List<OnboardingTemplateEntity> findByStatus(String status);

    List<OnboardingTemplateEntity> findByApplicableSegmentAndStatus(String segment, String status);

    Optional<OnboardingTemplateEntity> findFirstByApplicableSegmentAndStatusOrderByVersionDesc(String segment, String status);

    boolean existsByTemplateId(String templateId);
}

