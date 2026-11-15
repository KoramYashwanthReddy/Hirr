package com.hyrrapp.modules.support.technical.troubleshooting.repository;

import com.hyrrapp.modules.support.technical.troubleshooting.entity.SupportTroubleshootingPlaybookEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportTroubleshootingPlaybookRepository extends JpaRepository<SupportTroubleshootingPlaybookEntity, Long> {

    Optional<SupportTroubleshootingPlaybookEntity> findByPlaybookId(String playbookId);

    List<SupportTroubleshootingPlaybookEntity> findByIsActiveTrueOrderByCategoryAscTitleAsc();

    List<SupportTroubleshootingPlaybookEntity> findByCategoryAndIsActiveTrue(String category);

    Optional<SupportTroubleshootingPlaybookEntity> findByPlaybookIdAndIsActiveTrue(String playbookId);
}

