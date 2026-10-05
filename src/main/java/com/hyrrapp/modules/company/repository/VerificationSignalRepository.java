package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.VerificationSignal;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface VerificationSignalRepository extends JpaRepository<VerificationSignal, Long> {

    List<VerificationSignal> findByVerificationCaseId(Long verificationCaseId);
}
