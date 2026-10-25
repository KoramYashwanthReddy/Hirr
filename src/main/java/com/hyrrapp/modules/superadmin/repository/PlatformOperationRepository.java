package com.hyrrapp.modules.superadmin.repository;

import com.hyrrapp.modules.superadmin.entity.PlatformOperation;
import com.hyrrapp.modules.superadmin.entity.PlatformOperationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlatformOperationRepository extends JpaRepository<PlatformOperation, Long> {
    Optional<PlatformOperation> findByOperationRef(String operationRef);
    Page<PlatformOperation> findByStatus(PlatformOperationStatus status, Pageable pageable);
    Page<PlatformOperation> findAllByOrderByCreatedAtDesc(Pageable pageable);
}
