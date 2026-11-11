package com.hyrrapp.modules.screening.repository;

import com.hyrrapp.modules.screening.entity.AccountScreeningCaseEntity;
import com.hyrrapp.modules.screening.model.ScreeningClassification;
import com.hyrrapp.modules.screening.model.ScreeningSubjectType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccountScreeningCaseRepository extends JpaRepository<AccountScreeningCaseEntity, Long> {

    Optional<AccountScreeningCaseEntity> findByScreeningReference(String screeningReference);

    Optional<AccountScreeningCaseEntity> findByIdAndCompanyId(Long id, Long companyId);

    List<AccountScreeningCaseEntity> findBySubjectTypeAndSubjectId(ScreeningSubjectType subjectType, Long subjectId);

    List<AccountScreeningCaseEntity> findBySubjectEmailIgnoreCase(String subjectEmail);

    List<AccountScreeningCaseEntity> findByReferralId(Long referralId);

    Page<AccountScreeningCaseEntity> findByCompanyId(Long companyId, Pageable pageable);

    Page<AccountScreeningCaseEntity> findByCompanyIdAndOverallClassification(
            Long companyId, ScreeningClassification overallClassification, Pageable pageable);

    long countByCompanyId(Long companyId);

    long countByCompanyIdAndOverallClassification(Long companyId, ScreeningClassification overallClassification);
}

