package com.hyrrapp.modules.company.repository;

import com.hyrrapp.modules.company.entity.CompanyOwnershipTransfer;
import com.hyrrapp.modules.company.entity.OwnershipTransferStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

@Repository
public interface CompanyOwnershipTransferRepository extends JpaRepository<CompanyOwnershipTransfer, Long> {

    Optional<CompanyOwnershipTransfer> findByToken(String token);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM CompanyOwnershipTransfer t WHERE t.token = :token")
    Optional<CompanyOwnershipTransfer> findByTokenForUpdate(@Param("token") String token);

    List<CompanyOwnershipTransfer> findByCompanyIdAndStatus(Long companyId, OwnershipTransferStatus status);

    Optional<CompanyOwnershipTransfer> findFirstByCompanyIdAndStatusOrderByCreatedAtDesc(Long companyId, OwnershipTransferStatus status);

    Optional<CompanyOwnershipTransfer> findByCompanyIdAndCurrentOwnerIdAndStatus(Long companyId, Long currentOwnerId, OwnershipTransferStatus status);
}
