package com.hyrrapp.modules.support.incident.repository;

import com.hyrrapp.modules.support.incident.entity.MajorIncidentCaseLinkEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MajorIncidentCaseLinkRepository extends JpaRepository<MajorIncidentCaseLinkEntity, Long> {

    List<MajorIncidentCaseLinkEntity> findByIncidentId(Long incidentId);

    List<MajorIncidentCaseLinkEntity> findByCaseId(String caseId);

    Optional<MajorIncidentCaseLinkEntity> findByIncidentIdAndCaseId(Long incidentId, String caseId);

    boolean existsByIncidentIdAndCaseId(Long incidentId, String caseId);

    long countByIncidentId(Long incidentId);

    void deleteByIncidentIdAndCaseId(Long incidentId, String caseId);
}

