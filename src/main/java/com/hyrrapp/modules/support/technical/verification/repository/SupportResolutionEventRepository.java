package com.hyrrapp.modules.support.technical.verification.repository;

import com.hyrrapp.modules.support.technical.verification.entity.SupportResolutionEventEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportResolutionEventRepository extends JpaRepository<SupportResolutionEventEntity, Long> {

    List<SupportResolutionEventEntity> findByResolutionIdOrderByCreatedAtDesc(Long resolutionId);

    long countByResolutionId(Long resolutionId);
}

