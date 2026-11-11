package com.hyrrapp.modules.referral.completeness.repository;

import com.hyrrapp.modules.referral.completeness.entity.ReferralResumeValidationRuleResultEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ReferralResumeValidationRuleResultRepository extends JpaRepository<ReferralResumeValidationRuleResultEntity, Long> {

    List<ReferralResumeValidationRuleResultEntity> findByValidationIdOrderByIdAsc(Long validationId);

    void deleteByValidationId(Long validationId);
}

