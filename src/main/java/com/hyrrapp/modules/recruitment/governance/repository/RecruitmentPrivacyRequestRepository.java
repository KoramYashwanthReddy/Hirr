package com.hyrrapp.modules.recruitment.governance.repository;

import com.hyrrapp.modules.recruitment.governance.entity.RecruitmentPrivacyRequest;
import com.hyrrapp.modules.recruitment.governance.enums.PrivacyRequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RecruitmentPrivacyRequestRepository extends JpaRepository<RecruitmentPrivacyRequest, Long> {

    Optional<RecruitmentPrivacyRequest> findByRequestRef(String requestRef);

    List<RecruitmentPrivacyRequest> findByCandidateIdOrderByCreatedAtDesc(Long candidateId);

    List<RecruitmentPrivacyRequest> findByTenantIdOrderByCreatedAtDesc(Long tenantId);

    List<RecruitmentPrivacyRequest> findByStatus(PrivacyRequestStatus status);

    boolean existsByCandidateIdAndStatusIn(Long candidateId, List<PrivacyRequestStatus> statuses);
}

