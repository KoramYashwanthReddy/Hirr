package com.hyrrapp.modules.billing.enforcement.repository;

import com.hyrrapp.modules.billing.enforcement.entity.RecruitmentIdempotencyRecordEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface RecruitmentIdempotencyRecordRepository extends JpaRepository<RecruitmentIdempotencyRecordEntity, Long> {

    Optional<RecruitmentIdempotencyRecordEntity> findByCompanyIdAndIdempotencyKeyAndOperation(
            Long companyId,
            String idempotencyKey,
            String operation
    );
}

