package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyOwnershipTransfer;
import com.hyrrapp.modules.company.entity.OwnershipTransferStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyOwnershipTransferRepository extends JpaRepository<CompanyOwnershipTransfer, Long> {

    Optional<CompanyOwnershipTransfer> findByToken(String token);

    List<CompanyOwnershipTransfer> findByCompanyIdAndStatus(Long companyId, OwnershipTransferStatus status);

    Optional<CompanyOwnershipTransfer> findByCompanyIdAndCurrentOwnerIdAndStatus(Long companyId, Long currentOwnerId, OwnershipTransferStatus status);
}
