package com.hyrrapp.modules.support.billing.repository;

import com.hyrrapp.modules.support.billing.entity.SupportCaseVerificationCheckEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupportCaseVerificationCheckRepository extends JpaRepository<SupportCaseVerificationCheckEntity, Long> {

    List<SupportCaseVerificationCheckEntity> findByVerificationIdOrderByCreatedAtAsc(Long verificationId);

    List<SupportCaseVerificationCheckEntity> findByVerificationId(Long verificationId);

    void deleteByVerificationId(Long verificationId);
}
