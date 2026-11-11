package com.hyrrapp.modules.referral.event.repository;

import com.hyrrapp.modules.referral.event.entity.RecruitmentEventFailureEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RecruitmentEventFailureRepository extends JpaRepository<RecruitmentEventFailureEntity, Long> {

    Optional<RecruitmentEventFailureEntity> findByEventId(String eventId);

    Page<RecruitmentEventFailureEntity> findByResolved(Boolean resolved, Pageable pageable);

    Page<RecruitmentEventFailureEntity> findByTenantIdAndResolved(String tenantId, Boolean resolved, Pageable pageable);

    Page<RecruitmentEventFailureEntity> findByTenantId(String tenantId, Pageable pageable);

    long countByResolvedFalse();

    long countByTenantIdAndResolvedFalse(String tenantId);
}

