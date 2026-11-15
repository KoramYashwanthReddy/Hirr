package com.hyrrapp.modules.support.technical.repository;

import com.hyrrapp.modules.support.technical.entity.SupportDiagnosticHandoffEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportDiagnosticHandoffRepository extends JpaRepository<SupportDiagnosticHandoffEntity, Long> {

    Optional<SupportDiagnosticHandoffEntity> findByHandoffId(String handoffId);

    List<SupportDiagnosticHandoffEntity> findByCaseIdOrderByCreatedAtDesc(String caseId);

    List<SupportDiagnosticHandoffEntity> findByToEngineerIdAndStatus(String engineerId, String status);

    List<SupportDiagnosticHandoffEntity> findByToTeamIdAndStatus(String teamId, String status);

    long countByToEngineerIdAndStatus(String engineerId, String status);

    long countByStatus(String status);
}

