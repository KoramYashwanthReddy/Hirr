package com.hyrrapp.modules.recruitment.governance.repository;

import com.hyrrapp.modules.recruitment.governance.entity.RecruitmentLegalHold;
import com.hyrrapp.modules.recruitment.governance.enums.LegalHoldScopeType;
import com.hyrrapp.modules.recruitment.governance.enums.LegalHoldStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecruitmentLegalHoldRepository extends JpaRepository<RecruitmentLegalHold, Long> {

    Optional<RecruitmentLegalHold> findByHoldRef(String holdRef);

    List<RecruitmentLegalHold> findByStatus(LegalHoldStatus status);

    List<RecruitmentLegalHold> findByScopeTypeAndTargetIdAndStatus(
            LegalHoldScopeType scopeType, Long targetId, LegalHoldStatus status);

    boolean existsByScopeTypeAndTargetIdAndStatus(
            LegalHoldScopeType scopeType, Long targetId, LegalHoldStatus status);
}

