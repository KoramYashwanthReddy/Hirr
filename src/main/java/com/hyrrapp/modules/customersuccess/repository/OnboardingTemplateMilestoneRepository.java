package com.hyrrapp.modules.customersuccess.repository;

import com.hyrrapp.modules.customersuccess.entity.OnboardingTemplateMilestoneEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface OnboardingTemplateMilestoneRepository extends JpaRepository<OnboardingTemplateMilestoneEntity, Long> {

    Optional<OnboardingTemplateMilestoneEntity> findByMilestoneDefId(String milestoneDefId);

    List<OnboardingTemplateMilestoneEntity> findByTemplate_TemplateIdOrderByDisplayOrderAsc(String templateId);
}

