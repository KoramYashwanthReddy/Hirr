package com.hyrrapp.common.audit.repository;

import com.hyrrapp.common.audit.entity.AuditChainPartitionEntity;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface AuditChainPartitionRepository extends JpaRepository<AuditChainPartitionEntity, Long> {

    Optional<AuditChainPartitionEntity> findByPartitionKey(String partitionKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM AuditChainPartitionEntity p WHERE p.partitionKey = :partitionKey")
    Optional<AuditChainPartitionEntity> findByPartitionKeyWithLock(@Param("partitionKey") String partitionKey);
}

