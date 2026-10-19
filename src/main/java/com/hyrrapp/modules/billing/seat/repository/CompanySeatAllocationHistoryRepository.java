package com.hyrrapp.modules.billing.seat.repository;

import com.hyrrapp.modules.billing.seat.CompanySeatAllocationHistoryEntity;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CompanySeatAllocationHistoryRepository extends JpaRepository<CompanySeatAllocationHistoryEntity, Long> {

    List<CompanySeatAllocationHistoryEntity> findByCompanyIdOrderByCreatedAtDesc(Long companyId);

    Page<CompanySeatAllocationHistoryEntity> findByCompanyId(Long companyId, Pageable pageable);

    List<CompanySeatAllocationHistoryEntity> findByAllocationIdOrderByCreatedAtDesc(Long allocationId);
}
