package com.hyrrapp.modules.support.technical.reproduction.repository;

import com.hyrrapp.modules.support.technical.reproduction.entity.SupportEngineeringHandoffEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportEngineeringHandoffRepository extends JpaRepository<SupportEngineeringHandoffEntity, Long> {

    Optional<SupportEngineeringHandoffEntity> findByHandoffId(String handoffId);

    List<SupportEngineeringHandoffEntity> findByCaseIdOrderByCreatedAtDesc(String caseId);

    List<SupportEngineeringHandoffEntity> findByReportIdOrderByCreatedAtDesc(String reportId);

    List<SupportEngineeringHandoffEntity> findByTargetEngineeringTeamOrderByCreatedAtDesc(String targetEngineeringTeam);

    List<SupportEngineeringHandoffEntity> findByStatusOrderByCreatedAtDesc(String status);

    long countByCaseId(String caseId);
}

