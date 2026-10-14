package com.hyrrapp.modules.featureflag.repository;

import com.hyrrapp.modules.featureflag.dto.AuditOutcome;
import com.hyrrapp.modules.featureflag.entity.FeatureAuditEvent;
import com.hyrrapp.modules.featureflag.entity.FeatureAuditEventType;
import com.hyrrapp.modules.featureflag.entity.FeatureAuditResourceType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FeatureAuditEventRepository extends JpaRepository<FeatureAuditEvent, Long>, JpaSpecificationExecutor<FeatureAuditEvent> {

    Optional<FeatureAuditEvent> findTopByOrderBySequenceNumberDesc();

    Optional<FeatureAuditEvent> findByEventId(String eventId);

    List<FeatureAuditEvent> findByFeatureKeyOrderByTimestampDesc(String featureKey);

    List<FeatureAuditEvent> findByResourceTypeAndResourceIdOrderByTimestampDesc(FeatureAuditResourceType resourceType, Long resourceId);

    List<FeatureAuditEvent> findAllByOrderBySequenceNumberAsc();

    long countByOutcome(AuditOutcome outcome);

    long countByEventType(FeatureAuditEventType eventType);

    @Query("SELECT e.featureKey, COUNT(e) FROM FeatureAuditEvent e WHERE e.featureKey IS NOT NULL AND e.eventType = 'CONFIG_CHANGE' GROUP BY e.featureKey ORDER BY COUNT(e) DESC")
    List<Object[]> findTopChangedFeatures(Pageable pageable);
}
