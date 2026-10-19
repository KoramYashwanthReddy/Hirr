package com.hyrrapp.modules.billing.organization;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface BillingOwnershipTransferRepository extends JpaRepository<BillingOwnershipTransferEntity, Long> {

    Optional<BillingOwnershipTransferEntity> findByTransferToken(String transferToken);

    List<BillingOwnershipTransferEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    List<BillingOwnershipTransferEntity> findByCompanyIdAndStatus(Long companyId, BillingOwnershipTransferStatus status);

    List<BillingOwnershipTransferEntity> findByTargetOwnerUserIdAndStatus(Long targetOwnerUserId, BillingOwnershipTransferStatus status);
}
