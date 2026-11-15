package com.hyrrapp.common.contract.repository;

import com.hyrrapp.common.contract.entity.SupportContractVerificationEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SupportContractVerificationRepository extends JpaRepository<SupportContractVerificationEntity, Long> {

    Optional<SupportContractVerificationEntity> findByVerificationId(String verificationId);

    List<SupportContractVerificationEntity> findByContractIdOrderByExecutedAtDesc(String contractId);

    List<SupportContractVerificationEntity> findByStatus(String status);

    List<SupportContractVerificationEntity> findAllByOrderByExecutedAtDesc();

    long countByStatus(String status);
}

