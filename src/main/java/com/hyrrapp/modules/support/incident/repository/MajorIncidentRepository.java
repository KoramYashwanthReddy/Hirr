package com.hyrrapp.modules.support.incident.repository;

import com.hyrrapp.modules.support.incident.entity.MajorIncidentEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface MajorIncidentRepository extends JpaRepository<MajorIncidentEntity, Long> {

    Optional<MajorIncidentEntity> findByIncidentReference(String incidentReference);

    boolean existsByIncidentReference(String incidentReference);

    long countByStatus(String status);

    long countBySeverity(String severity);

    long countBySeverityAndStatusIn(String severity, Collection<String> statuses);

    long countByStatusIn(Collection<String> statuses);

    long countByStatusInAndIncidentCommanderIdIsNull(Collection<String> statuses);

    long countByStatusAndResolvedAtAfter(String status, LocalDateTime resolvedAfter);

    List<MajorIncidentEntity> findTop10ByOrderByDeclaredAtDesc();

    Page<MajorIncidentEntity> findByStatusIn(Collection<String> statuses, Pageable pageable);

    @Query("SELECT m FROM MajorIncidentEntity m WHERE " +
           "(:keyword IS NULL OR LOWER(m.title) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "  OR LOWER(m.incidentReference) LIKE LOWER(CONCAT('%', :keyword, '%')) " +
           "  OR LOWER(m.description) LIKE LOWER(CONCAT('%', :keyword, '%'))) AND " +
           "(:severity IS NULL OR m.severity = :severity) AND " +
           "(:status IS NULL OR m.status = :status) AND " +
           "(:category IS NULL OR m.category = :category) AND " +
           "(:commanderId IS NULL OR m.incidentCommanderId = :commanderId)")
    Page<MajorIncidentEntity> searchIncidents(
            @Param("keyword") String keyword,
            @Param("severity") String severity,
            @Param("status") String status,
            @Param("category") String category,
            @Param("commanderId") String commanderId,
            Pageable pageable
    );
}

