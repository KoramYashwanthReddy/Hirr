package com.hyrrapp.modules.support.technical.troubleshooting.repository;

import com.hyrrapp.modules.support.technical.troubleshooting.entity.SupportTroubleshootingPlaybookStepEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportTroubleshootingPlaybookStepRepository extends JpaRepository<SupportTroubleshootingPlaybookStepEntity, Long> {

    Optional<SupportTroubleshootingPlaybookStepEntity> findByStepId(String stepId);

    List<SupportTroubleshootingPlaybookStepEntity> findByPlaybookIdOrderByStepOrderAsc(String playbookId);

    Optional<SupportTroubleshootingPlaybookStepEntity> findByPlaybookIdAndStepId(String playbookId, String stepId);

    Optional<SupportTroubleshootingPlaybookStepEntity> findByPlaybookIdAndStepOrder(String playbookId, Integer stepOrder);
}

