package com.hyrrapp.common.observability.repository;

import com.hyrrapp.common.observability.entity.ObservabilityInvestigationTraceEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface ObservabilityInvestigationTraceRepository extends JpaRepository<ObservabilityInvestigationTraceEntity, Long> {

    List<ObservabilityInvestigationTraceEntity> findByTraceIdOrderByRecordedAtAsc(String traceId);

    List<ObservabilityInvestigationTraceEntity> findByCorrelationIdOrderByRecordedAtAsc(String correlationId);

    List<ObservabilityInvestigationTraceEntity> findTop50ByOrderByRecordedAtDesc();

    Optional<ObservabilityInvestigationTraceEntity> findBySpanId(String spanId);
}

