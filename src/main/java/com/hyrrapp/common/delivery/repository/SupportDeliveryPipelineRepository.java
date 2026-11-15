package com.hyrrapp.common.delivery.repository;

import com.hyrrapp.common.delivery.entity.SupportDeliveryPipelineEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportDeliveryPipelineRepository extends JpaRepository<SupportDeliveryPipelineEntity, Long> {
    Optional<SupportDeliveryPipelineEntity> findByPipelineId(String pipelineId);
    List<SupportDeliveryPipelineEntity> findByEnabledTrue();
    List<SupportDeliveryPipelineEntity> findByTargetEnvironment(String targetEnvironment);
    boolean existsByPipelineId(String pipelineId);
}

